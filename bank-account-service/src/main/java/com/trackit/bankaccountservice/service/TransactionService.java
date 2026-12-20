package com.trackit.bankaccountservice.service;

import com.trackit.bankaccountservice.category.Categoriser;
import com.trackit.bankaccountservice.category.RuleBook;
import com.trackit.bankaccountservice.dto.PagedResponseDTO;
import com.trackit.bankaccountservice.dto.TransactionCreateDTO;
import com.trackit.bankaccountservice.dto.TransactionResponseDTO;
import com.trackit.bankaccountservice.dto.TransactionUpdateDTO;
import com.trackit.bankaccountservice.dto.UncategorisedGroupResponseDTO;
import com.trackit.bankaccountservice.dto.UncategorisedGroupsResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.mapper.TransactionMapper;
import com.trackit.bankaccountservice.model.*;
import com.trackit.bankaccountservice.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@RequiredArgsConstructor
@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final BankAccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final RuleBook ruleBook;
    private final TransactionMapper mapper;
    private final Categoriser categoriser;

    // Queries

    public PagedResponseDTO<TransactionResponseDTO> getTransactions(UUID userId, TransactionFilter filter,
                                                                    Pageable pageable) {
        return PagedResponseDTO.from(transactionRepository.findFiltered(userId, filter, pageable)
                .map(mapper::toResponseDTO));
    }

    //Uncategorised transactions of these accounts, or of all with none, grouped as remembering a choice for one of
    //them would sort them: by the other account's number, else by who it's with, and by the way the money went
    public UncategorisedGroupsResponseDTO getUncategorisedGroups(UUID userId, List<UUID> accountIds) {
        List<Transaction> open = transactionRepository.findByUserIdAndCategoryIsNull(userId).stream()
                .filter(transaction -> accountIds == null || accountIds.isEmpty()
                        || accountIds.contains(transaction.getAccount().getId()))
                .sorted(NEWEST_FIRST)
                .toList();
        Map<String, List<Transaction>> groups = open.stream()
                .collect(Collectors.groupingBy(TransactionService::sortedWith, LinkedHashMap::new, Collectors.toList()));
        //The largest first, then the one with the newest transaction
        List<UncategorisedGroupResponseDTO> largestFirst = groups.values().stream()
                .sorted(Comparator.comparingInt((List<Transaction> group) -> group.size()).reversed())
                .map(group -> new UncategorisedGroupResponseDTO(group.getFirst().getPayee(), group.size(),
                        group.stream().limit(GROUP_EXAMPLES).map(mapper::toResponseDTO).toList()))
                .toList();
        return new UncategorisedGroupsResponseDTO(open.size(), largestFirst);
    }

    public TransactionResponseDTO getTransactionById(UUID id, UUID userId) {
        Transaction transaction = transactionRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));
        return mapper.toResponseDTO(transaction);
    }

    // Commands

    @Transactional
    public TransactionResponseDTO createTransaction(UUID userId, TransactionCreateDTO request) {
        BankAccount account = accountRepository.findByIdAndUserId(request.getAccountId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + request.getAccountId()));

        // Idempotency - if this external transaction was already imported return existing
        if (request.getExternalId() != null) {
            return transactionRepository.findByAccountIdAndExternalId(
                            account.getId(), request.getExternalId())
                    .map(mapper::toResponseDTO)
                    .orElseGet(() -> saveNewTransaction(request, account, userId));
        }

        return saveNewTransaction(request, account, userId);
    }

    @Transactional
    public TransactionResponseDTO updateTransaction(UUID id, UUID userId, TransactionUpdateDTO request) {
        Transaction existing = transactionRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));

        // Resolve category only if caller is changing it
        Category category = request.getCategoryId() != null ? category(request.getCategoryId(), userId) : null;
        Transaction updated = transactionRepository.save(mapper.applyUpdate(existing, request, category));

        if (category != null && request.isRememberForMerchant() && ruleBook.remember(userId, updated, category)) {
            categoriser.categorise(userId);
        }
        return mapper.toResponseDTO(updated);
    }

    public void deleteTransaction(UUID id, UUID userId) {
        Transaction transaction = transactionRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));

        // Imported transactions are the source of truth - only manual ones can be removed
        if (!transaction.isManual()) {
            throw new IllegalArgumentException("Only manually created transactions can be deleted");
        }

        transactionRepository.delete(transaction);
    }

    // Categorises everything again except the user's own choices. Returns how many changed.
    public int reapplyRules(UUID userId) {
        return categoriser.categorise(userId);
    }

    // Helpers

    private static final int GROUP_EXAMPLES = 3;
    private static final Comparator<Transaction> NEWEST_FIRST =
            Comparator.comparing(Transaction::getBookingDate).thenComparing(Transaction::getId).reversed();

    //What remembering a choice for it would cover, so that one choice sorts the whole group
    private static String sortedWith(Transaction transaction) {
        RuleBook.Cover cover = RuleBook.coverOf(transaction);
        return cover == null ? "alone " + transaction.getId() : cover.key();
    }

    // One of the categories every user has, or one of the user's own
    private Category category(UUID categoryId, UUID userId) {
        return categoryRepository.findById(categoryId)
                .filter(found -> found.getUserId() == null || found.getUserId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
    }

    private TransactionResponseDTO saveNewTransaction(TransactionCreateDTO request, BankAccount account, UUID userId) {
        Transaction transaction = mapper.toEntity(request, account, userId);

        if (request.getCategoryId() != null) {
            transaction.setCategory(category(request.getCategoryId(), userId));
            transaction.setCategorizationStatus(CategorizationStatus.MANUAL);
            return mapper.toResponseDTO(transactionRepository.save(transaction));
        }
        Transaction saved = transactionRepository.save(transaction);
        categoriser.categorise(userId);
        return mapper.toResponseDTO(saved);
    }
}

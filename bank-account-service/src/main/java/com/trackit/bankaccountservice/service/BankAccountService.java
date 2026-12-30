package com.trackit.bankaccountservice.service;

import com.trackit.bankaccountservice.dto.BankAccountCreateDTO;
import com.trackit.bankaccountservice.dto.BankAccountResponseDTO;
import com.trackit.bankaccountservice.dto.BankAccountUpdateDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.mapper.BankAccountMapper;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.BankConnection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.BankConnectionRepository;
import com.trackit.bankaccountservice.repository.GoalRepository;
import com.trackit.bankaccountservice.repository.ImportBatchRepository;
import com.trackit.bankaccountservice.repository.ImportIssueRepository;
import com.trackit.bankaccountservice.repository.SyncLogRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.category.Categoriser;
import com.trackit.bankaccountservice.category.RuleBook;
import com.trackit.bankaccountservice.category.RuleLearner;
import com.trackit.bankaccountservice.category.SystemCategory;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class BankAccountService {

    private final BankAccountRepository accountRepository;
    private final BankConnectionRepository connectionRepository;
    private final TransactionRepository transactionRepository;
    private final ImportBatchRepository importBatchRepository;
    private final ImportIssueRepository importIssueRepository;
    private final SyncLogRepository syncLogRepository;
    private final GoalRepository goalRepository;
    private final Categoriser categoriser;
    private final CategoryRepository categoryRepository;
    private final RuleBook ruleBook;
    private final RuleLearner ruleLearner;
    private final Clock clock;
    private final BankAccountMapper accountMapper;

    //Queries
    public List<BankAccountResponseDTO> getAllAccountsForUser(UUID userId) {
        return accountRepository.findByUserId(userId)
                .stream()
                .map(accountMapper::toResponseDTO)
                .toList();
    }

    public BankAccountResponseDTO getAccountById(UUID id, UUID userId) {
        BankAccount account = accountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
        return accountMapper.toResponseDTO(account);
    }

    //Commands
    public BankAccountResponseDTO createAccount(UUID userId, BankAccountCreateDTO request) {
        //Verify the connection exists and belongs to this user
        BankConnection connection = connectionRepository.findByIdAndUserId(request.getConnectionId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Connection not found: " + request.getConnectionId()));

        //Idempotency - skip if this external account was already imported
        return accountRepository.findByConnectionIdAndExternalAccountId(
                connection.getId(), request.getExternalAccountId())
                .map(accountMapper::toResponseDTO)
                .orElseGet(() -> accountMapper.toResponseDTO(accountRepository.save(accountMapper.toEntity(request, connection, userId))));
    }

    public BankAccountResponseDTO updateAccount(UUID id, UUID userId, BankAccountUpdateDTO request) {
        BankAccount existing = accountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
        BankAccount updated = accountMapper.applyUpdate(existing, request);
        return accountMapper.toResponseDTO(accountRepository.save(updated));
    }

    public BankAccountResponseDTO updateBalance(UUID id, UUID userId, BigDecimal current, BigDecimal available) {
        BankAccount account = accountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
        account.setCurrentBalance(current);
        account.setAvailableBalance(available);
        account.setBalanceUpdatedAt(LocalDateTime.now());
        return accountMapper.toResponseDTO(accountRepository.save(account));
    }

    //Hides it from the menu. Its history stays and counts until today, and a bank stops updating it.
    public BankAccountResponseDTO closeAccount(UUID id, UUID userId) {
        BankAccount account = owned(id, userId);
        account.setActive(false);
        account.setClosedOn(LocalDate.now(clock));
        return accountMapper.toResponseDTO(accountRepository.save(account));
    }

    public BankAccountResponseDTO reopenAccount(UUID id, UUID userId) {
        BankAccount account = owned(id, userId);
        account.setActive(true);
        account.setClosedOn(null);
        return accountMapper.toResponseDTO(accountRepository.save(account));
    }

    //For good, with its transactions and imported files. A connected bank doesn't bring it back.
    @Transactional
    public void deleteAccount(UUID id, UUID userId) {
        BankAccount account = owned(id, userId);
        //The categories chosen for its transactions would go with them, so they're kept as rules first
        ruleLearner.learn(userId);
        //It was the user's, so money moved to and from it stays a transfer between their own accounts
        if (account.getIban() != null && !account.getIban().isBlank()) {
            categoryRepository.findByCode(SystemCategory.OWN_TRANSFER.name()).ifPresent(category ->
                    ruleBook.rememberAccount(userId, account.getIban(), nameOf(account), category));
        }
        transactionRepository.deleteByAccountId(account.getId());
        importIssueRepository.deleteByAccountId(account.getId());
        importBatchRepository.deleteByAccountId(account.getId());
        syncLogRepository.forgetAccount(account.getId());
        goalRepository.forgetAccount(account.getId());
        accountRepository.delete(account);
        categoriser.categorise(userId);
    }

    private static String nameOf(BankAccount account) {
        return account.getDisplayName() != null && !account.getDisplayName().isBlank()
                ? account.getDisplayName() : account.getName();
    }

    private BankAccount owned(UUID id, UUID userId) {
        return accountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
    }
}

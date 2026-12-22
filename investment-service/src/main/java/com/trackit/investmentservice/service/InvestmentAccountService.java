package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.InvestmentAccountCreateDTO;
import com.trackit.investmentservice.dto.InvestmentAccountResponseDTO;
import com.trackit.investmentservice.dto.InvestmentAccountUpdateDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.mapper.InvestmentAccountMapper;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import com.trackit.investmentservice.model.ImportBatch;
import com.trackit.investmentservice.model.ImportStatus;
import com.trackit.investmentservice.repository.ImportBatchRepository;
import com.trackit.investmentservice.repository.ImportIssueRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.LotRepository;
import com.trackit.investmentservice.repository.LotSaleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.util.Objects;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Service
public class InvestmentAccountService {
    private static final Logger log = LoggerFactory.getLogger(InvestmentAccountService.class);
    private final InvestmentAccountRepository investmentAccountRepository;
    private final InvestmentAccountMapper investmentAccountMapper;
    private final Clock clock;
    private final ImportBatchRepository importBatchRepository;
    private final ImportIssueRepository importIssueRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final LotRepository lotRepository;
    private final LotSaleRepository lotSaleRepository;
    private final FileStorageService fileStorageService;
    private final AccountHistoryService accountHistoryService;

    //Queries
    public List<InvestmentAccountResponseDTO> getAllAccountsForUser(UUID userId) {
        return investmentAccountRepository.findByUserId(userId)
                .stream()
                .map(investmentAccountMapper::toResponseDTO)
                .collect(Collectors.toList());
    }

    public InvestmentAccountResponseDTO getAccountById(UUID id, UUID userId) {
        InvestmentAccount account = investmentAccountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
        return investmentAccountMapper.toResponseDTO(account);
    }

    //Commands
    public InvestmentAccountResponseDTO createAccount(UUID userId, InvestmentAccountCreateDTO request) {
        InvestmentAccount account = investmentAccountMapper.toEntity(request, userId);
        return investmentAccountMapper.toResponseDTO(investmentAccountRepository.save(account));
    }

    public InvestmentAccountResponseDTO updateAccount(UUID id, UUID userId, InvestmentAccountUpdateDTO request) {
        InvestmentAccount existing = investmentAccountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
        InvestmentAccount updated = investmentAccountMapper.applyUpdate(existing, request);
        return investmentAccountMapper.toResponseDTO(investmentAccountRepository.save(updated));
    }

    //Its past still counts, up to the day it was closed. Closing it again keeps that day.
    //One with nothing left on it, such as an old account added for its history, ended with its last transaction.
    public InvestmentAccountResponseDTO closeAccount(UUID id, UUID userId) {
        InvestmentAccount existing = investmentAccountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
        if (existing.getClosedAt() == null) {
            existing.setClosedAt(accountHistoryService.emptySince(existing)
                    .map(day -> day.atStartOfDay(clock.getZone()).toInstant()).orElseGet(clock::instant));
        }
        return investmentAccountMapper.toResponseDTO(investmentAccountRepository.save(existing));
    }

    //For good, with everything imported into it. Open or closed.
    @Transactional
    public void deleteAccount(UUID id, UUID userId) {
        InvestmentAccount account = investmentAccountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
        List<ImportBatch> batches = importBatchRepository.findByAccount_IdOrderByCreatedAtDesc(id);
        if (batches.stream().anyMatch(batch -> batch.getStatus() == ImportStatus.PENDING
                || batch.getStatus() == ImportStatus.PROCESSING)) {
            throw new IllegalStateException("An import is still running on this account. Wait for it or stop it first.");
        }

        lotSaleRepository.deleteForAccount(id);
        lotRepository.deleteForAccount(id);
        transactionRepository.deleteForAccount(id);
        importIssueRepository.deleteForAccount(id);
        importBatchRepository.deleteAll(batches);
        investmentAccountRepository.delete(account);

        //Only once the rows are really gone, so a failure can't leave them without their files
        List<String> files = batches.stream().map(ImportBatch::getS3Key).filter(Objects::nonNull).toList();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                files.forEach(file -> {
                    try {
                        fileStorageService.deleteFile(file);
                    } catch (RuntimeException e) {
                        log.warn("An imported file of a deleted account was not deleted", e);
                    }
                });
            }
        });
    }

    public InvestmentAccountResponseDTO reopenAccount(UUID id, UUID userId) {
        InvestmentAccount existing = investmentAccountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
        existing.setClosedAt(null);
        return investmentAccountMapper.toResponseDTO(investmentAccountRepository.save(existing));
    }
}

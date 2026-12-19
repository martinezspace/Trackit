package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.ImportBatchCreateDTO;
import com.trackit.investmentservice.dto.ImportBatchResponseDTO;
import com.trackit.investmentservice.dto.ImportIssueResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.mapper.ImportBatchMapper;
import com.trackit.investmentservice.model.ImportBatch;
import com.trackit.investmentservice.model.ImportStatus;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.repository.ImportBatchRepository;
import com.trackit.investmentservice.repository.ImportIssueRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ImportBatchService {

    private final ImportBatchRepository importBatchRepository;
    private final ImportIssueRepository importIssueRepository;
    private final InvestmentAccountRepository investmentAccountRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final InvestmentTransactionService transactionService;
    private final HoldingService holdingService;
    private final ImportBatchMapper importBatchMapper;

    //Queries

    //All batches for an account - newest first
    public List<ImportBatchResponseDTO> getAllBatchesForAccount(UUID accountId, UUID userId) {
        //Verify account belongs to user
        verifyAccountOwnership(accountId, userId);
        return importBatchRepository.findByAccount_IdOrderByCreatedAtDesc(accountId)
                .stream()
                .map(importBatchMapper::toResponseDTO)
                .collect(Collectors.toList());
    }

    //Single batch - used for status polling
    public ImportBatchResponseDTO getBatchById(UUID batchId, UUID accountId, UUID userId) {
        verifyAccountOwnership(accountId, userId);
        ImportBatch batch = importBatchRepository.findByIdAndAccount_Id(batchId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Import Batch Not Found: " + batchId));
        ImportBatchResponseDTO response = importBatchMapper.toResponseDTO(batch);
        //Each row is saved on its own, so one that stopped halfway can have added some
        if (batch.getStatus() != ImportStatus.COMPLETED && batch.getStatus() != ImportStatus.CANCELLED) {
            response.setSavedSoFar(transactionRepository.countByBatch_IdAndCancelledAtIsNull(batchId));
        }
        return response;
    }

    //Rows that were skipped or failed, so nothing disappears without a reason
    public List<ImportIssueResponseDTO> getIssues(UUID batchId, UUID accountId, UUID userId) {
        verifyAccountOwnership(accountId, userId);
        importBatchRepository.findByIdAndAccount_Id(batchId, accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Import Batch Not Found: " + batchId));
        return importIssueRepository.findByBatch_IdOrderByRowNumberAsc(batchId)
                .stream()
                .map(importBatchMapper::toIssueDTO)
                .toList();
    }

    //Commands
    public ImportBatchResponseDTO createBatch(ImportBatchCreateDTO request, UUID userId) {
        InvestmentAccount account = verifyAccountOwnership(request.getAccountId(), userId);

        //Prevent concurrent imports on same account
        boolean hasActiveImport = importBatchRepository.existsByAccount_IdAndStatusIn(
                request.getAccountId(),
                List.of(ImportStatus.PENDING, ImportStatus.PROCESSING)
        );
        if (hasActiveImport) {
            throw new IllegalStateException("An import is already in progress for this account");
        }

        //Build and save batch - status defaults to PENDING
        ImportBatch batch = new ImportBatch();
        batch.setAccount(account);
        batch.setBrokerFormat(request.getBrokerFormat());
        batch.setFilename(request.getFilename());

        return importBatchMapper.toResponseDTO(importBatchRepository.save(batch));
    }

    //Undoes an import, whether it is still running, finished or failed halfway
    @Transactional
    public ImportBatchResponseDTO cancelBatch(UUID batchId, UUID accountId, UUID userId) {
        verifyAccountOwnership(accountId, userId);
        //Locked, so a running import can't save another row in between
        ImportBatch batch = importBatchRepository.findAndLockById(batchId)
                .filter(found -> found.getAccount().getId().equals(accountId))
                .orElseThrow(() -> new ResourceNotFoundException("Import Batch Not Found: " + batchId));

        if (batch.getStatus() == ImportStatus.CANCELLED) {
            throw new IllegalStateException("This import is already cancelled");
        }

        transactionService.cancelAllTransactionsForBatch(batchId);
        batch.setStatus(ImportStatus.CANCELLED);
        ImportBatch savedBatch = importBatchRepository.save(batch);
        holdingService.recalculateHoldings(accountId);

        return importBatchMapper.toResponseDTO(savedBatch);
    }

    //Helper
    private InvestmentAccount verifyAccountOwnership(UUID accountId, UUID userId) {
        return investmentAccountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account Not Found: " + accountId));
    }
}

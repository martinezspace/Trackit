package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.CsvParser;
import com.trackit.investmentservice.csv.FileFormatException;
import com.trackit.investmentservice.csv.NationaleNederlandenPpkParser;
import com.trackit.investmentservice.csv.ParsedFile;
import com.trackit.investmentservice.csv.ParsedFile.RowIssue;
import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.csv.Trading212StandardParser;
import com.trackit.investmentservice.csv.XtbStandardParser;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.ImportBatch;
import com.trackit.investmentservice.model.ImportIssue;
import com.trackit.investmentservice.model.ImportStatus;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.IssueKind;
import com.trackit.investmentservice.repository.ImportBatchRepository;
import com.trackit.investmentservice.repository.ImportIssueRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ImportProcessingService {

    private static final Logger log = LoggerFactory.getLogger(ImportProcessingService.class);

    private final FileStorageService fileStorageService;
    private final ImportBatchRepository importBatchRepository;
    private final ImportIssueRepository importIssueRepository;
    private final InvestmentAccountRepository accountRepository;
    private final TransactionImporter transactionImporter;
    private final HoldingService holdingService;
    private final Trading212StandardParser trading212StandardParser;
    private final NationaleNederlandenPpkParser nationaleNederlandenPpkParser;
    private final XtbStandardParser xtbStandardParser;

    //Runs in background thread - called from ImportService
    //@Async works correctly because it's called outside the class
    @Async
    public void processImportAsync(UUID batchId, UUID accountId, BrokerFormat brokerFormat, String s3Key) {
        ImportBatch batch = importBatchRepository.findById(batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + batchId));

        batch.setStatus(ImportStatus.PROCESSING);
        importBatchRepository.save(batch);

        try {
            InvestmentAccount account = accountRepository.findById(accountId)
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountId));

            saveRows(readFile(s3Key, brokerFormat), batch, account);

            //Before marking it completed, so that a client that sees COMPLETED also sees the new holdings
            holdingService.recalculateHoldings(accountId);
            batch.setStatus(ImportStatus.COMPLETED);
            log.info("Import completed - batchId: {}, new: {}, duplicate: {}, skipped: {}, failed: {}", batchId,
                    batch.getNewCount(), batch.getDuplicateCount(), batch.getSkippedCount(), batch.getFailedCount());
        } catch (FileFormatException e) {
            batch.setStatus(ImportStatus.FAILED);
            batch.setFailureReason(e.getMessage());
            log.warn("Import failed - batchId: {}, reason: {}", batchId, e.getMessage());
        } catch (Exception e) {
            batch.setStatus(ImportStatus.FAILED);
            batch.setFailureReason("Something went wrong on our side");
            log.error("Import failed - batchId: {}", batchId, e);
        }
        batch.setFinishedAt(Instant.now());
        importBatchRepository.save(batch);
    }

    private ParsedFile readFile(String s3Key, BrokerFormat brokerFormat) throws IOException {
        try (InputStream fileStream = fileStorageService.downloadFile(s3Key)) {
            return selectParser(brokerFormat).parse(fileStream);
        }
    }

    private void saveRows(ParsedFile file, ImportBatch batch, InvestmentAccount account) {
        List<RowIssue> issues = new ArrayList<>(file.getIssues());
        int newCount = 0;
        int duplicateCount = 0;

        for (ParsedTransaction parsed : file.getTransactions()) {
            try {
                if (transactionImporter.save(parsed, batch, account)) {
                    newCount++;
                } else {
                    duplicateCount++;
                }
            } catch (RuntimeException e) {
                //Only the type, because database errors repeat the row's values
                log.warn("Could not save row {} of batch {}: {}", parsed.getRowNumber(), batch.getId(),
                        e.getClass().getSimpleName());
                issues.add(new RowIssue(parsed.getRowNumber(), IssueKind.FAILED, "This row couldn't be saved"));
            }
        }

        importIssueRepository.saveAll(issues.stream().map(issue -> toEntity(issue, batch)).toList());

        int skippedCount = (int) issues.stream().filter(issue -> issue.kind() == IssueKind.SKIPPED).count();
        batch.setNewCount(newCount);
        batch.setDuplicateCount(duplicateCount);
        batch.setSkippedCount(skippedCount);
        batch.setFailedCount(issues.size() - skippedCount);
    }

    private ImportIssue toEntity(RowIssue issue, ImportBatch batch) {
        ImportIssue entity = new ImportIssue();
        entity.setBatch(batch);
        entity.setRowNumber(issue.rowNumber());
        entity.setKind(issue.kind());
        entity.setReason(issue.reason().substring(0, Math.min(255, issue.reason().length())));
        return entity;
    }

    private CsvParser selectParser(BrokerFormat brokerFormat) {
        return switch (brokerFormat) {
            case TRADING212_STANDARD -> trading212StandardParser;
            case NATIONALE_NEDERLANDEN_PPK -> nationaleNederlandenPpkParser;
            case XTB_STANDARD -> xtbStandardParser;
            default -> throw new FileFormatException("Files from this broker aren't supported yet");
        };
    }
}

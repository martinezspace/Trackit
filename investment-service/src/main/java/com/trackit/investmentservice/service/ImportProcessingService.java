package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.CsvParser;
import com.trackit.investmentservice.csv.FileFormatException;
import com.trackit.investmentservice.csv.NationaleNederlandenPpkParser;
import com.trackit.investmentservice.csv.ParsedFile;
import com.trackit.investmentservice.csv.ParsedFile.RowIssue;
import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.csv.Trading212StandardParser;
import com.trackit.investmentservice.csv.MbankEmaklerParser;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ImportProcessingService {

    private static final Logger log = LoggerFactory.getLogger(ImportProcessingService.class);

    private final FileStorageService fileStorageService;
    private final ImportBatchRepository importBatchRepository;
    private final ImportIssueRepository importIssueRepository;
    private final InvestmentAccountRepository accountRepository;
    private final ImportRun importRun;
    private final TransactionImporter transactionImporter;
    private final ImportRates importRates;
    private final HoldingService holdingService;
    private final Trading212StandardParser trading212StandardParser;
    private final NationaleNederlandenPpkParser nationaleNederlandenPpkParser;
    private final XtbStandardParser xtbStandardParser;
    private final MbankEmaklerParser mbankEmaklerParser;

    //Runs in background thread - called from ImportService
    //@Async works correctly because it's called outside the class
    @Async
    public void processImportAsync(UUID batchId, UUID accountId, BrokerFormat brokerFormat, String s3Key) {
        if (!importRun.start(batchId)) return;

        try {
            ImportBatch batch = importBatchRepository.findById(batchId)
                    .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + batchId));
            InvestmentAccount account = accountRepository.findById(accountId)
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountId));

            Optional<Counts> counts = saveRows(readFile(s3Key, brokerFormat), batch, account);
            if (counts.isEmpty()) {
                log.info("Import stopped - batchId: {}", batchId);
                return;
            }

            //Before marking it completed, so that a client that sees COMPLETED also sees the new holdings
            //A missing rate only leaves amounts empty until FxRateUpdateJob fills them in
            importRates.loadFor(accountId);
            holdingService.recalculateHoldings(accountId);

            importRun.finish(batchId, ImportStatus.COMPLETED, counts.get()::applyTo);
            log.info("Import completed - batchId: {}, {}", batchId, counts.get());
        } catch (FileFormatException e) {
            log.warn("Import failed - batchId: {}, reason: {}", batchId, e.getMessage());
            importRun.finish(batchId, ImportStatus.FAILED, batch -> batch.setFailureReason(e.getMessage()));
        } catch (Exception e) {
            log.error("Import failed - batchId: {}", batchId, e);
            importRun.finish(batchId, ImportStatus.FAILED,
                    batch -> batch.setFailureReason("Something went wrong on our side"));
        }
    }

    private record Counts(int saved, int duplicate, int skipped, int failed) {
        void applyTo(ImportBatch batch) {
            batch.setNewCount(saved);
            batch.setDuplicateCount(duplicate);
            batch.setSkippedCount(skipped);
            batch.setFailedCount(failed);
        }
    }

    private ParsedFile readFile(String s3Key, BrokerFormat brokerFormat) throws IOException {
        try (InputStream fileStream = fileStorageService.downloadFile(s3Key)) {
            return selectParser(brokerFormat).parse(fileStream);
        }
    }

    //Empty when the import was cancelled along the way
    private Optional<Counts> saveRows(ParsedFile file, ImportBatch batch, InvestmentAccount account) {
        List<RowIssue> issues = new ArrayList<>(file.getIssues());
        int saved = 0;
        int duplicate = 0;

        for (ParsedTransaction parsed : file.getTransactions()) {
            try {
                switch (transactionImporter.save(parsed, batch, account)) {
                    case SAVED -> saved++;
                    case DUPLICATE -> duplicate++;
                    case IMPORT_STOPPED -> {
                        return Optional.empty();
                    }
                }
            } catch (RuntimeException e) {
                //Only the type, because database errors repeat the row's values
                log.warn("Could not save row {} of batch {}: {}", parsed.getRowNumber(), batch.getId(),
                        e.getClass().getSimpleName());
                issues.add(new RowIssue(parsed.getRowNumber(), IssueKind.FAILED, "This row couldn't be saved"));
            }
        }

        importIssueRepository.saveAll(issues.stream().map(issue -> toEntity(issue, batch)).toList());

        int skipped = (int) issues.stream().filter(issue -> issue.kind() == IssueKind.SKIPPED).count();
        return Optional.of(new Counts(saved, duplicate, skipped, issues.size() - skipped));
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
            case MBANK_STANDARD -> mbankEmaklerParser;
            default -> throw new FileFormatException("Files from this broker aren't supported yet");
        };
    }
}

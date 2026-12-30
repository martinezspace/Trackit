package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.BossaParser;
import com.trackit.investmentservice.csv.BrokerFields;
import com.trackit.investmentservice.csv.CsvParser;
import com.trackit.investmentservice.csv.DegiroParser;
import com.trackit.investmentservice.csv.FileFormatException;
import com.trackit.investmentservice.csv.IngBrokerParser;
import com.trackit.investmentservice.csv.InteractiveBrokersParser;
import com.trackit.investmentservice.csv.MatchedFileParser;
import com.trackit.investmentservice.csv.MbankEmaklerParser;
import com.trackit.investmentservice.csv.NationaleNederlandenPpkParser;
import com.trackit.investmentservice.csv.ParsedFile;
import com.trackit.investmentservice.csv.ParsedFile.RowIssue;
import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.csv.PkoBrokerParser;
import com.trackit.investmentservice.csv.RevolutParser;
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
import com.trackit.investmentservice.service.ListedHoldingsCheck.Mismatch;
import com.trackit.tables.ColumnMatch;
import com.trackit.tables.MatchedFile;
import com.trackit.tables.TableException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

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
    private final InstrumentMatcher instrumentMatcher;
    private final ImportRates importRates;
    private final HoldingService holdingService;
    private final ListedHoldingsCheck listedHoldingsCheck;
    private final Trading212StandardParser trading212StandardParser;
    private final NationaleNederlandenPpkParser nationaleNederlandenPpkParser;
    private final XtbStandardParser xtbStandardParser;
    private final MbankEmaklerParser mbankEmaklerParser;
    private final InteractiveBrokersParser interactiveBrokersParser;
    private final RevolutParser revolutParser;
    private final DegiroParser degiroParser;
    private final BossaParser bossaParser;
    private final PkoBrokerParser pkoBrokerParser;
    private final IngBrokerParser ingBrokerParser;
    private final MatchedFileParser matchedFileParser;

    //Runs in background thread - called from ImportService
    //@Async works correctly because it's called outside the class
    @Async
    public void processImportAsync(UUID batchId, UUID accountId, BrokerFormat brokerFormat, String s3Key, ColumnMatch match) {
        if (!importRun.start(batchId)) return;

        try {
            ImportBatch batch = importBatchRepository.findById(batchId)
                    .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + batchId));
            InvestmentAccount account = accountRepository.findById(accountId)
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountId));

            ParsedFile file = brokerFormat == BrokerFormat.OTHER ? readMatched(s3Key, match, account) : readFile(s3Key, brokerFormat);
            Optional<Counts> saved = saveRows(file, batch, account);
            if (saved.isEmpty()) {
                log.info("Import stopped - batchId: {}", batchId);
                return;
            }

            instrumentMatcher.choosePrimaryListings(accountId);
            //Before marking it completed, so that a client that sees COMPLETED also sees the new holdings
            //A missing rate only leaves amounts empty until FxRateUpdateJob fills them in
            importRates.loadFor(accountId);
            holdingService.recalculateHoldings(accountId);

            Counts counts = saved.get().checked(saveMismatches(account, file, brokerFormat, batch));
            importRun.finish(batchId, ImportStatus.COMPLETED, counts::applyTo);
            log.info("Import completed - batchId: {}, {}", batchId, counts);
        } catch (FileFormatException | TableException e) {
            log.warn("Import failed - batchId: {}, reason: {}", batchId, e.getMessage());
            importRun.finish(batchId, ImportStatus.FAILED, batch -> batch.setFailureReason(e.getMessage()));
        } catch (Exception e) {
            log.error("Import failed - batchId: {}", batchId, e);
            importRun.finish(batchId, ImportStatus.FAILED,
                    batch -> batch.setFailureReason("Something went wrong on our side"));
            //The rows that were saved count, so the lots have to include them
            recalculateAfterFailure(accountId);
        }
    }

    private void recalculateAfterFailure(UUID accountId) {
        try {
            holdingService.recalculateHoldings(accountId);
        } catch (RuntimeException e) {
            log.error("Holdings not recalculated after a failed import - accountId: {}", accountId, e);
        }
    }

    //Mismatched is null when the file lists nothing to check against
    private record Counts(int saved, int duplicate, int skipped, int unknown, int failed, Integer mismatched) {
        Counts checked(Integer mismatched) {
            return new Counts(saved, duplicate, skipped, unknown, failed, mismatched);
        }

        void applyTo(ImportBatch batch) {
            batch.setNewCount(saved);
            batch.setDuplicateCount(duplicate);
            batch.setSkippedCount(skipped);
            batch.setUnknownCount(unknown);
            batch.setFailedCount(failed);
            batch.setMismatchCount(mismatched);
        }
    }

    //Compares the holdings with what the broker lists. Null when the file doesn't list them, or is older than what's known.
    private Integer saveMismatches(InvestmentAccount account, ParsedFile file, BrokerFormat source, ImportBatch batch) {
        Optional<List<Mismatch>> mismatches = listedHoldingsCheck.check(account, file, source);
        if (mismatches.isEmpty()) return null;
        importIssueRepository.saveAll(mismatches.get().stream().map(mismatch -> {
            ImportIssue entity = toEntity(new RowIssue(mismatch.rowNumber(), IssueKind.MISMATCH, mismatch.reason()), batch);
            entity.setInstrument(mismatch.instrument());
            return entity;
        }).toList());
        return mismatches.get().size();
    }

    private ParsedFile readFile(String s3Key, BrokerFormat brokerFormat) throws IOException {
        try (InputStream fileStream = fileStorageService.downloadFile(s3Key)) {
            return selectParser(brokerFormat).parse(fileStream);
        }
    }

    private ParsedFile readMatched(String s3Key, ColumnMatch match, InvestmentAccount account) throws IOException {
        try (InputStream fileStream = fileStorageService.downloadFile(s3Key)) {
            return matchedFileParser.parse(MatchedFile.of(fileStream.readAllBytes(), match, BrokerFields.RULES,
                    fingerprint -> Optional.empty()), account);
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

        Map<IssueKind, Long> kinds = issues.stream().collect(Collectors.groupingBy(RowIssue::kind, Collectors.counting()));
        return Optional.of(new Counts(saved, duplicate, count(kinds, IssueKind.SKIPPED), count(kinds, IssueKind.UNKNOWN),
                count(kinds, IssueKind.FAILED), null));
    }

    private static int count(Map<IssueKind, Long> kinds, IssueKind kind) {
        return kinds.getOrDefault(kind, 0L).intValue();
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
            case INTERACTIVE_BROKERS_STANDARD -> interactiveBrokersParser;
            case REVOLUT_STANDARD -> revolutParser;
            case DEGIRO_STANDARD -> degiroParser;
            case BOSSA_STANDARD -> bossaParser;
            case PKO_STANDARD -> pkoBrokerParser;
            case ING_STANDARD -> ingBrokerParser;
            case OTHER -> throw new IllegalArgumentException("The columns of this file have to be matched");
        };
    }
}

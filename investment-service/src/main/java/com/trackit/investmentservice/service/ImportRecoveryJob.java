package com.trackit.investmentservice.service;

import com.trackit.investmentservice.model.ImportBatch;
import com.trackit.investmentservice.model.ImportStatus;
import com.trackit.investmentservice.repository.ImportBatchRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

//Imports run in memory, so a restart ends them without a word
//Left alone they would block every new import into that account
@Component
@RequiredArgsConstructor
public class ImportRecoveryJob {

    private static final Logger log = LoggerFactory.getLogger(ImportRecoveryJob.class);
    private static final Duration TIMEOUT = Duration.ofMinutes(10);

    private final ImportBatchRepository importBatchRepository;
    private final ImportRun importRun;
    private final HoldingService holdingService;
    private final Clock clock;

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void failStuckImports() {
        Instant cutoff = clock.instant().minus(TIMEOUT);
        List<ImportBatch> stuck = importBatchRepository.findByStatusInAndLastProgressAtBefore(
                List.of(ImportStatus.PENDING, ImportStatus.PROCESSING), cutoff);
        for (ImportBatch batch : stuck) {
            if (importRun.giveUp(batch.getId(), cutoff)) {
                log.warn("Import {} made no progress and was marked as failed", batch.getId());
                //The rows that were saved count
                holdingService.recalculateHoldings(batch.getAccount().getId());
            }
        }
    }
}

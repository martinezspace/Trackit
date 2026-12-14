package com.trackit.investmentservice.service;

import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.model.ImportBatch;
import com.trackit.investmentservice.model.ImportStatus;
import com.trackit.investmentservice.repository.ImportBatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;

//Status changes of a running import. The user can cancel it at any moment, so every step
//locks the batch and checks its status first, instead of overwriting what happened meanwhile.
@Service
@RequiredArgsConstructor
public class ImportRun {

    private final ImportBatchRepository importBatchRepository;
    private final Clock clock;

    //Returns false when the import was cancelled before it started
    @Transactional
    public boolean start(UUID batchId) {
        ImportBatch batch = lock(batchId);
        if (batch.getStatus() != ImportStatus.PENDING) return false;
        batch.setStatus(ImportStatus.PROCESSING);
        batch.setLastProgressAt(clock.instant());
        return true;
    }

    //Part of saving a row, so a cancelled import can't add another one. Returns false when it has to stop.
    @Transactional
    public boolean progress(UUID batchId) {
        ImportBatch batch = lock(batchId);
        if (batch.getStatus() != ImportStatus.PROCESSING) return false;
        batch.setLastProgressAt(clock.instant());
        return true;
    }

    //Does nothing when the import was cancelled or given up on in the meantime
    @Transactional
    public void finish(UUID batchId, ImportStatus status, Consumer<ImportBatch> result) {
        ImportBatch batch = lock(batchId);
        if (batch.getStatus() != ImportStatus.PROCESSING) return;
        batch.setStatus(status);
        batch.setFinishedAt(clock.instant());
        result.accept(batch);
    }

    //Returns false when it made progress after all
    @Transactional
    public boolean giveUp(UUID batchId, Instant noProgressSince) {
        ImportBatch batch = lock(batchId);
        boolean running = batch.getStatus() == ImportStatus.PENDING || batch.getStatus() == ImportStatus.PROCESSING;
        if (!running || !batch.getLastProgressAt().isBefore(noProgressSince)) return false;
        batch.setStatus(ImportStatus.FAILED);
        batch.setFinishedAt(clock.instant());
        batch.setFailureReason("The import was interrupted. Import the file again, rows that were already saved won't be doubled.");
        return true;
    }

    private ImportBatch lock(UUID batchId) {
        return importBatchRepository.findAndLockById(batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Import Batch Not Found: " + batchId));
    }
}

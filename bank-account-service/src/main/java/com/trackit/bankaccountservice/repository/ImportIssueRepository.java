package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.ImportIssue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

import java.util.List;
import java.util.UUID;

public interface ImportIssueRepository extends JpaRepository<ImportIssue, UUID> {

    List<ImportIssue> findByBatch_IdOrderByRowNumberAsc(UUID batchId);

    @Modifying
    @Query("DELETE FROM ImportIssue i WHERE i.batch.id IN (SELECT b.id FROM ImportBatch b WHERE b.account.id = :accountId)")
    void deleteByAccountId(UUID accountId);
}

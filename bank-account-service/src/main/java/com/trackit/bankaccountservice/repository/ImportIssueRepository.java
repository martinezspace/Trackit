package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.ImportIssue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ImportIssueRepository extends JpaRepository<ImportIssue, UUID> {

    List<ImportIssue> findByBatch_IdOrderByRowNumberAsc(UUID batchId);
}

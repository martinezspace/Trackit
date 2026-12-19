package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.ImportIssue;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ImportIssueRepository extends JpaRepository<ImportIssue, UUID> {

    @EntityGraph(attributePaths = "instrument")
    List<ImportIssue> findByBatch_IdOrderByRowNumberAsc(UUID batchId);
}

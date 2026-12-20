package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.ImportBatch;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ImportBatchRepository extends JpaRepository<ImportBatch, UUID> {

    @EntityGraph(attributePaths = "account")
    List<ImportBatch> findByUserIdOrderByCreatedAtDesc(UUID userId);

    @EntityGraph(attributePaths = "account")
    List<ImportBatch> findByUserIdAndAccount_IdOrderByCreatedAtDesc(UUID userId, UUID accountId);

    @EntityGraph(attributePaths = "account")
    Optional<ImportBatch> findByIdAndUserId(UUID id, UUID userId);

    @Modifying
    @Query("DELETE FROM ImportBatch b WHERE b.account.id = :accountId")
    void deleteByAccountId(UUID accountId);
}

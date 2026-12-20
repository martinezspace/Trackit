package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.TransactionRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TransactionRuleRepository extends JpaRepository<TransactionRule, UUID> {

    // Active rules only, ordered by priority descending - highest priority evaluated first
    List<TransactionRule> findByUserIdAndActiveTrueOrderByPriorityDesc(UUID userId);

    //Also the ones the user deleted, which are kept switched off
    List<TransactionRule> findByUserId(UUID userId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM TransactionRule r WHERE r.category.id = :categoryId")
    void deleteByCategoryId(UUID categoryId);

    // Ownership check - always verify rule belongs to this user before any operation
    Optional<TransactionRule> findByIdAndUserId(UUID id, UUID userId);
}
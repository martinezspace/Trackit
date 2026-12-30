package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.BudgetLimit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BudgetLimitRepository extends JpaRepository<BudgetLimit, UUID> {

    List<BudgetLimit> findByUserId(UUID userId);
}

package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.BudgetPeriodChoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface BudgetPeriodRepository extends JpaRepository<BudgetPeriodChoice, UUID> {
}

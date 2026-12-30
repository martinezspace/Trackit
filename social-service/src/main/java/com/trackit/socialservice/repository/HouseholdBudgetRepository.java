package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.HouseholdBudget;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface HouseholdBudgetRepository extends JpaRepository<HouseholdBudget, UUID> {
}

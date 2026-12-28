package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.NotRecurring;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotRecurringRepository extends JpaRepository<NotRecurring, UUID> {

    List<NotRecurring> findByUserId(UUID userId);

    Optional<NotRecurring> findByUserIdAndPayeeAndCurrency(UUID userId, String payee, String currency);
}

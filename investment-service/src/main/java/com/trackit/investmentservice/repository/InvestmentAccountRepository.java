package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.InvestmentAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import javax.swing.text.html.Option;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InvestmentAccountRepository extends JpaRepository<InvestmentAccount, UUID> {

    // All accounts for a user
    List<InvestmentAccount> findByUserId(UUID userId);

    // Active accounts only - used for holding and price enrichment
    List<InvestmentAccount> findByUserIdAndClosedAtIsNull(UUID userId);

    //Other transactions that lock the same account wait until this one is done
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM InvestmentAccount a WHERE a.id = :id")
    Optional<InvestmentAccount> findAndLockById(UUID id);

    //Ownership check - always verify account belongs to this user before operation
    Optional<InvestmentAccount> findByIdAndUserId(UUID id, UUID userId);
}

package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.Lot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LotRepository extends JpaRepository<Lot, UUID> {

    List<Lot> findByAccount_IdOrderByOpenedOnAsc(UUID accountId);

    //Open accounts that still have some of it
    @Query("""
            SELECT DISTINCT l.account.id FROM Lot l
            WHERE l.account.userId = :userId AND l.account.closedAt IS NULL
              AND l.instrument.id = :instrumentId AND l.remaining > 0
            """)
    List<UUID> findAccountsHolding(UUID userId, UUID instrumentId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM Lot l WHERE l.account.id = :accountId")
    void deleteForAccount(UUID accountId);

    //Accounts to recalculate once the missing exchange rates are there
    @Query("SELECT DISTINCT l.account.id FROM Lot l WHERE l.cost IS NULL OR l.costPln IS NULL")
    List<UUID> findAccountsWithMissingRates();
}

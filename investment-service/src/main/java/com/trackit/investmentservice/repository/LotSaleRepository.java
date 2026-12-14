package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.LotSale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LotSaleRepository extends JpaRepository<LotSale, UUID> {

    List<LotSale> findByAccount_Id(UUID accountId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM LotSale s WHERE s.account.id = :accountId")
    void deleteForAccount(UUID accountId);

    @Query("SELECT DISTINCT s.account.id FROM LotSale s WHERE s.proceeds IS NULL OR s.proceedsPln IS NULL")
    List<UUID> findAccountsWithMissingRates();
}

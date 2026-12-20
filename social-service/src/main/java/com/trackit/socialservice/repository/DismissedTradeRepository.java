package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.DismissedTrade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DismissedTradeRepository extends JpaRepository<DismissedTrade, DismissedTrade.Key> {

    @Query("select d.tradeId from DismissedTrade d where d.userId = :userId and d.tradeId in :tradeIds")
    List<UUID> dismissedOf(@Param("userId") UUID userId, @Param("tradeIds") Collection<UUID> tradeIds);
}

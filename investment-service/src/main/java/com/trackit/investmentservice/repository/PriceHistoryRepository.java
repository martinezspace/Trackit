package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.PriceHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

//Prices belong to a listing. These all use the instrument's primary one.
@Repository
public interface PriceHistoryRepository extends JpaRepository<PriceHistory, UUID> {

    @Query("""
            SELECT p FROM PriceHistory p
            WHERE p.listing.instrument.id = :instrumentId AND p.listing.primary = true
            ORDER BY p.priceDate DESC
            LIMIT 1
            """)
    Optional<PriceHistory> findLatest(UUID instrumentId);

    //Price history for a date range - used for portfolio charts
    // e.g. last 30 days, last 90, last year
    @Query("""
            SELECT p FROM PriceHistory p
            WHERE p.listing.instrument.id = :instrumentId AND p.listing.primary = true
              AND p.priceDate BETWEEN :from AND :to
            ORDER BY p.priceDate
            """)
    List<PriceHistory> findBetween(UUID instrumentId, LocalDate from, LocalDate to);

    //Prevents duplicate inserts if PriceWorker runs twice
    @Query("""
            SELECT COUNT(p) > 0 FROM PriceHistory p
            WHERE p.listing.instrument.id = :instrumentId AND p.listing.primary = true
              AND p.priceDate = :priceDate
            """)
    boolean existsForDate(UUID instrumentId, LocalDate priceDate);

    //Every price of these instruments, for daily values
    @Query("""
            SELECT p FROM PriceHistory p JOIN FETCH p.listing
            WHERE p.listing.instrument.id IN :instrumentIds AND p.listing.primary = true
            """)
    List<PriceHistory> findAllForInstruments(Collection<UUID> instrumentIds);

    //The newest price of each instrument, in one query
    @Query("""
            SELECT p FROM PriceHistory p
            WHERE p.listing.instrument.id IN :instrumentIds AND p.listing.primary = true
              AND p.priceDate = (SELECT MAX(n.priceDate) FROM PriceHistory n WHERE n.listing = p.listing)
            """)
    List<PriceHistory> findLatestForInstruments(Collection<UUID> instrumentIds);
}

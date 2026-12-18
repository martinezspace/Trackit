package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InstrumentRepository extends JpaRepository<Instrument, UUID> {

    //Lookup by ISIN - priary way to find an instrument
    //Files without one go through InstrumentAliasRepository instead
    Optional<Instrument> findByIsin(String isin);

    //Instruments listed under this ticker whose ISIN, if known, is this one. Oldest first.
    @Query("""
            SELECT DISTINCT i FROM Instrument i JOIN i.listings l
            WHERE l.ticker = :ticker AND (i.isin IS NULL OR i.isin = :isin)
            ORDER BY i.createdAt, i.id
            """)
    List<Instrument> findByTickerAndIsinOrNone(String ticker, String isin);

    //Filter by type
    List<Instrument> findByInstrumentType(InstrumentType instrumentType);

    //Existence checks
    boolean existsByIsin(String isin);
    boolean existsByName(String name);

    //Everything the user has a transaction with, including shares they sold
    @Query("""
            SELECT DISTINCT i FROM Instrument i LEFT JOIN FETCH i.listings
            WHERE i.id IN (SELECT t.instrument.id FROM InvestmentTransaction t
                           WHERE t.account.userId = :userId AND t.cancelledAt IS NULL)
            ORDER BY i.name, i.id
            """)
    List<Instrument> findTradedBy(UUID userId);
}

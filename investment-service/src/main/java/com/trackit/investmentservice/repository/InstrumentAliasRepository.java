package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.InstrumentAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface InstrumentAliasRepository extends JpaRepository<InstrumentAlias, UUID> {

    Optional<InstrumentAlias> findBySourceAndRawTicker(BrokerFormat source, String rawTicker);

    //For instruments without a ticker, such as PPK funds
    Optional<InstrumentAlias> findBySourceAndRawTickerIsNullAndRawName(BrokerFormat source, String rawName);
}

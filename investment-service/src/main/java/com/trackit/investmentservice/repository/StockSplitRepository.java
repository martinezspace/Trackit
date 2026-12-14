package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.StockSplit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface StockSplitRepository extends JpaRepository<StockSplit, UUID> {

    List<StockSplit> findByInstrument_IdOrderBySplitDateAsc(UUID instrumentId);

    List<StockSplit> findByInstrument_IdInOrderBySplitDateAsc(Collection<UUID> instrumentIds);

    Optional<StockSplit> findByIdAndInstrument_Id(UUID id, UUID instrumentId);

    boolean existsByInstrument_IdAndSplitDate(UUID instrumentId, LocalDate splitDate);
}

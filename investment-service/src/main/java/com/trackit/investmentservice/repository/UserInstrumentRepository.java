package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.UserInstrument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserInstrumentRepository extends JpaRepository<UserInstrument, UUID> {

    List<UserInstrument> findByUserId(UUID userId);

    List<UserInstrument> findByUserIdAndMergedIntoIsNotNull(UUID userId);

    Optional<UserInstrument> findByUserIdAndInstrument_Id(UUID userId, UUID instrumentId);
}

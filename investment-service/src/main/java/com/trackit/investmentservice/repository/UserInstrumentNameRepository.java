package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.UserInstrumentName;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserInstrumentNameRepository extends JpaRepository<UserInstrumentName, UUID> {

    Optional<UserInstrumentName> findByUserIdAndBrokerAndName(UUID userId, String broker, String name);
}

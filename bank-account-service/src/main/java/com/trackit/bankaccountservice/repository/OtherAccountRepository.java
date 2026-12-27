package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.OtherAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OtherAccountRepository extends JpaRepository<OtherAccount, UUID> {

    List<OtherAccount> findByUserId(UUID userId);

    Optional<OtherAccount> findByUserIdAndNumber(UUID userId, String number);
}

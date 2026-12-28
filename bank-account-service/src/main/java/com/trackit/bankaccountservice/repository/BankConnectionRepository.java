package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.BankConnection;
import com.trackit.bankaccountservice.model.ConnectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BankConnectionRepository extends JpaRepository<BankConnection, UUID> {

    //All connections for a user
    List<BankConnection> findByUserId(UUID userId);

    //Whether the user ever connected a bank, not counting attempts they didn't finish
    boolean existsByUserIdAndStatusNot(UUID userId, ConnectionStatus status);

    //Ownership check - always verify account belongs to this user before operation
    Optional<BankConnection> findByIdAndUserId(UUID id, UUID userId);

    // Used by scheduler to sync all active connections
    List<BankConnection> findByStatus(ConnectionStatus status);
}

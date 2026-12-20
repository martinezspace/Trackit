package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.SyncLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface SyncLogRepository extends JpaRepository<SyncLog, UUID> {

    // Paginated - connections accumulate many sync logs over time
    Page<SyncLog> findByConnectionIdOrderByStartedAtDesc(UUID connectionId, Pageable pageable);

    //The log of a connection stays after one of its accounts is deleted
    @Modifying
    @Query("UPDATE SyncLog s SET s.account = null WHERE s.account.id = :accountId")
    void forgetAccount(UUID accountId);
}

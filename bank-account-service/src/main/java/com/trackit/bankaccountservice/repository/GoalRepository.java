package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.Goal;
import com.trackit.bankaccountservice.model.GoalKind;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GoalRepository extends JpaRepository<Goal, UUID> {

    List<Goal> findByUserIdOrderByCreatedAt(UUID userId);

    Optional<Goal> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByUserIdAndKind(UUID userId, GoalKind kind);

    //Its goals stay, and say that an account has to be chosen again
    @Modifying
    @Query("UPDATE Goal g SET g.accountId = null, g.accountSource = null WHERE g.accountId = :accountId")
    void forgetAccount(UUID accountId);
}

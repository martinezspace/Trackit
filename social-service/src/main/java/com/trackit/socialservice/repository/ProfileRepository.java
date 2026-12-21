package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Profile;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProfileRepository extends JpaRepository<Profile, UUID> {

    Optional<Profile> findByHandle(String handle);

    /**
     * People whose handle starts with the text or whose name contains it, apart from the one searching and anyone
     * either of them blocked. The text must already be lowercase, with % and _ escaped by a backslash.
     */
    @Query("""
            select p from Profile p
            where p.userId <> :userId
              and (p.handle like concat(:text, '%') escape '\\' or lower(p.displayName) like concat('%', :text, '%') escape '\\')
              and not exists (select b from Block b
                              where (b.blockerId = :userId and b.blockedId = p.userId)
                                 or (b.blockerId = p.userId and b.blockedId = :userId))
            order by p.handle""")
    List<Profile> search(@Param("userId") UUID userId, @Param("text") String text, Limit limit);

    //Those that exist, held until the transaction ends. Always in the same order, so that two at once can't deadlock.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Profile p where p.userId in :userIds order by p.userId")
    List<Profile> lock(@Param("userIds") Collection<UUID> userIds);

    //Only ever forward, so that an older page open somewhere else doesn't make notifications new again
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Profile p set p.notificationsSeenAt = :until
            where p.userId = :userId and (p.notificationsSeenAt is null or p.notificationsSeenAt < :until)""")
    void markSeen(@Param("userId") UUID userId, @Param("until") LocalDateTime until);
}

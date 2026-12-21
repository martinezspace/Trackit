package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Follow;
import com.trackit.socialservice.model.FollowStatus;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface FollowRepository extends JpaRepository<Follow, Follow.Key> {

    //Who follows someone, or asks to
    List<Follow> findByFolloweeIdAndStatus(UUID followeeId, FollowStatus status);

    List<Follow> findByFolloweeId(UUID followeeId);

    //Whom someone follows or asked to follow
    List<Follow> findByFollowerId(UUID followerId);

    List<Follow> findByFollowerIdInAndStatus(java.util.Collection<UUID> followerIds, FollowStatus status);

    //Who asked to follow someone between two moments, answered or not, the newest first
    @Query("""
            select f from Follow f
            where f.followeeId = :userId and f.requestedAt > :after and f.requestedAt < :before
            order by f.requestedAt desc, f.followerId""")
    List<Follow> requestsTo(@Param("userId") UUID userId, @Param("after") LocalDateTime after,
                            @Param("before") LocalDateTime before, Limit limit);

    //Who accepted someone's request between two moments, the newest first
    @Query("""
            select f from Follow f
            where f.followerId = :userId and f.status = com.trackit.socialservice.model.FollowStatus.ACCEPTED
              and f.acceptedAt > :after and f.acceptedAt < :before
            order by f.acceptedAt desc, f.followeeId""")
    List<Follow> acceptancesOf(@Param("userId") UUID userId, @Param("after") LocalDateTime after,
                               @Param("before") LocalDateTime before, Limit limit);

    long countByFolloweeIdAndStatus(UUID followeeId, FollowStatus status);

    long countByFollowerIdAndStatus(UUID followerId, FollowStatus status);
}

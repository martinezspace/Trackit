package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Follow;
import com.trackit.socialservice.model.FollowStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FollowRepository extends JpaRepository<Follow, Follow.Key> {

    //Who follows someone, or asks to
    List<Follow> findByFolloweeIdAndStatus(UUID followeeId, FollowStatus status);

    List<Follow> findByFolloweeId(UUID followeeId);

    //Whom someone follows or asked to follow
    List<Follow> findByFollowerId(UUID followerId);

    long countByFolloweeIdAndStatus(UUID followeeId, FollowStatus status);

    long countByFollowerIdAndStatus(UUID followerId, FollowStatus status);
}

package com.trackit.socialservice.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

//One person following another, or asking to
@Entity
@Table(name = "follows")
@IdClass(Follow.Key.class)
@Getter
@Setter
@NoArgsConstructor
public class Follow {

    @Id
    @Column(name = "follower_id")
    private UUID followerId;

    @Id
    @Column(name = "followee_id")
    private UUID followeeId;

    @Enumerated(EnumType.STRING)
    private FollowStatus status;

    private LocalDateTime requestedAt;

    private LocalDateTime acceptedAt;

    public static Follow requested(UUID followerId, UUID followeeId, LocalDateTime at) {
        Follow follow = new Follow();
        follow.followerId = followerId;
        follow.followeeId = followeeId;
        follow.status = FollowStatus.REQUESTED;
        follow.requestedAt = at;
        return follow;
    }

    public boolean isAccepted() {
        return status == FollowStatus.ACCEPTED;
    }

    public record Key(UUID followerId, UUID followeeId) implements Serializable {
        public Key() {
            this(null, null);
        }
    }
}

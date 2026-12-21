package com.trackit.socialservice.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

//Who someone is to others: a name, a handle and a few words. No money here.
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "profiles")
public class Profile {

    //The ID every service knows the user by
    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    //Unique, in lower case
    @Column(nullable = false, length = 30)
    private String handle;

    @Column(name = "display_name", nullable = false, length = 60)
    private String displayName;

    @Column(length = 300)
    private String bio;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    //The time of the newest notification they've seen. Changed only by ProfileRepository.markSeen.
    @Column(name = "notifications_seen_at", insertable = false, updatable = false)
    private LocalDateTime notificationsSeenAt;
}

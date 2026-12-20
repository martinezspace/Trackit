package com.trackit.bankaccountservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

//A one-time value sent to the bank with the user, so that its answer can only finish what this user started
@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "auth_states")
public class AuthState {

    @Id
    @Column(length = 64, updatable = false, nullable = false)
    private String state;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "connection_id", nullable = false, updatable = false)
    private BankConnection connection;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;
}

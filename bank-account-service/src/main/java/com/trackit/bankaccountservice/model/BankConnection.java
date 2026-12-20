package com.trackit.bankaccountservice.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "bank_connections")
public class BankConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    //Cross-service reference - plain UUID
    @NotNull
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @NotNull
    @Size(max = 100)
    @Column(name = "institution_id", nullable = false, length = 100)
    private String institutionId;

    @NotBlank
    @Size(max = 255)
    @Column(name = "institution_name", nullable = false)
    private String institutionName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BankProvider provider = BankProvider.ENABLE_BANKING;

    //Enable Banking names a bank by its name and country
    @Column(nullable = false, length = 2)
    private String country;

    //The provider's session, encrypted. Empty until the user has approved at the bank, and after disconnecting.
    @Column(name = "encrypted_session", columnDefinition = "TEXT")
    private String encryptedSession;

    //Why the last sync failed, in words for the user. Never contains what the bank sent.
    @Column(name = "last_error")
    private String lastError;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ConnectionStatus status;

    //When the consent the user gave the bank ends, usually after 180 days
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    //Updated by sync logic each time a sync completes successfully
    //Used for incremental sync - fetch only transaction since this timestamp
    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

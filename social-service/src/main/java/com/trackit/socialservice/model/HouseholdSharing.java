package com.trackit.socialservice.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What one of two partners lets the other see, chosen with the invitation or on accepting it. It goes with the
 * partnership, so ending that takes everything back. Without one, nothing is shared.
 */
@Entity
@Table(name = "household_sharing")
@IdClass(HouseholdSharing.Key.class)
@Getter
@NoArgsConstructor
public class HouseholdSharing {

    @Id
    @Column(name = "partnership_id")
    private UUID partnershipId;

    @Id
    @Column(name = "user_id")
    private UUID userId;

    //Everything the user's followers see
    @Setter
    private boolean followerView;

    //Only the accounts that are shared
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "household_accounts", joinColumns = {
            @JoinColumn(name = "partnership_id", referencedColumnName = "partnership_id"),
            @JoinColumn(name = "user_id", referencedColumnName = "user_id")})
    @MapKeyColumn(name = "account_id")
    @Column(name = "level", nullable = false)
    @Enumerated(EnumType.STRING)
    @Setter(AccessLevel.NONE)
    private Map<UUID, HouseholdLevel> accounts = new HashMap<>();

    public HouseholdSharing(UUID partnershipId, UUID userId) {
        this.partnershipId = partnershipId;
        this.userId = userId;
    }

    public void shareOnly(Map<UUID, HouseholdLevel> chosen) {
        accounts.keySet().retainAll(chosen.keySet());
        accounts.putAll(chosen);
    }

    public record Key(UUID partnershipId, UUID userId) implements Serializable {
        public Key() {
            this(null, null);
        }
    }
}

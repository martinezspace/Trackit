package com.trackit.investmentservice.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "accounts")
public class InvestmentAccount {

    public static final String BONDS = "Obligacje skarbowe";

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(updatable = false, nullable = false)
    private UUID id;

    //Cross-service reference - plain UUID
    @NotNull
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private AccountType accountType;

    @NotBlank
    @Size(max = 100)
    @Column(name = "broker", nullable = false, length = 100)
    private String brokerName;

    //Nullable - user-defined label, most users won't set this initially
    @Size(max = 100)
    @Column(name = "name", length = 100)
    private String displayName;

    //Nullable - not all brokers provide one, user may not have it to hand
    @Size(max = 100)
    @Column(name = "account_number", length = 100)
    private String accountNumber;

    @NotNull
    @Size(min = 3, max = 3)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "PLN";

    //Set when the user closes the account - null while it is in use
    @Column(name = "closed_at")
    private Instant closedAt;

    //Nullable - free text field, user fills in optionally
    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    //Whether the files the user matched the columns of have no deposits. Worked out with the holdings.
    @Column(name = "only_trades", nullable = false)
    private boolean onlyTrades;

    //PKO gives no file with the money, so what's paid in and what waits on the account can't be known. The web app names
    //the broker (lib/brokers.ts). The same goes for any other broker whose files turn out to have only trades.
    public boolean hasOnlyTrades() {
        return onlyTrades || "PKO".equals(brokerName);
    }

    //Savings bonds, added by hand. What they pay goes to the user's bank account, never to this one. The web app names it too.
    public boolean holdsBonds() {
        return BONDS.equals(brokerName);
    }

    public boolean isActive() {
        return closedAt == null;
    }
}

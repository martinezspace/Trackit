package com.trackit.bankaccountservice.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@NoArgsConstructor
@Getter
@Setter
@Entity
@Table(name = "bank_accounts")
public class BankAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    //The bank connection this account comes through
    //Empty for an account filled from statement files. Connecting the bank later carries the account on.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "connection_id")
    private BankConnection connection;

    //Cross-service reference
    @NotNull
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    //The provider's ID of the account, used to fetch its transactions
    //The bank's own ID, when it came from a connection
    @Column(name = "external_account_id")
    private String externalAccountId;

    //IBAN - may be null for some account types
    @Size(max = 34)
    @Column(name = "iban", length = 34)
    private String iban;

    //What statement files say about the account when they don't name its number: the kind of file, the name in it and
    //the currency. The next file finds the account by it.
    @Size(max = 150)
    @Column(name = "statement_key", length = 150)
    private String statementKey;

    //User defined label shown in the UI - fals back to name if null
    @Size(max = 100)
    @Column(name = "display_name", length = 100)
    private String displayName;

    //Official account name from the bank e.g. "Current Account"
    @NotNull
    @Column(name = "name", nullable = false)
    private String name;

    //Whose account it is, as the bank writes it. Null when it didn't say.
    @Size(max = 255)
    @Column(name = "owner_name")
    private String ownerName;

    //e.g PLN, EUR, USD, GBP
    @Size(min = 3, max = 3)
    @NotNull
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", length = 20)
    private AccountType accountType;

    //Last known balance from the bank or a statement - not real-time
    @Column(name = "current_balance", precision = 15, scale = 2)
    private BigDecimal currentBalance;

    //Available balance excludes pending transactions - may differ from current
    @Column(name = "available_balance", precision = 15, scale = 2)
    private BigDecimal availableBalance;

    //When balances were last fetched - used to show staleness wrning in UI
    @Column(name = "balance_updated_at")
    private LocalDateTime balanceUpdatedAt;

    //Soft delete flag - deactivated instead of deleted to preserve transaction history
    //False once closed: it leaves the menu, and its history still counts until closedOn
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "closed_on")
    private LocalDate closedOn;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

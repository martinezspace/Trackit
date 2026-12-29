package com.trackit.investmentservice.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "transactions")
public class InvestmentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private InvestmentAccount account;

    //Nullable - only set for imported transactions
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    private ImportBatch batch;

    //Nullable - deposits, interest and account fees have no instrument
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instrument_id")
    private Instrument instrument;

    //What the file said, when the user merged that instrument into another one. Null otherwise.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "original_instrument_id")
    private Instrument originalInstrument;

    //Brokers own trans ID, or one built from the row - used for deduplication during import
    //Nullable - manual entries won't have external id
    @Size(max = 255)
    @Column(name = "external_id", length = 255)
    private String externalId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private TransactionType transactionType;

    //The broker's ID of the purchase, also on sales from it. Null when the file doesn't say.
    @Column(name = "position_id", length = 50)
    private String positionId;

    //Nullable - only trades always have one
    @Column(name = "quantity", precision = 24, scale = 10)
    private BigDecimal quantity;

    //Price per unit, in priceCurrency
    @Column(name = "price", precision = 20, scale = 8)
    private BigDecimal price;

    //Nullable - not every broker says. Can differ from currency, e.g. a US share bought from a EUR account
    @Size(min = 3, max = 3)
    @Column(name = "price_currency", length = 3)
    private String priceCurrency;

    //What moved on the account, after fees and taxes. Always positive.
    @NotNull
    @Column(name = "amount", nullable = false, precision = 20, scale = 4)
    private BigDecimal amount;

    @NotNull
    @Size(min = 3, max = 3)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    //Already included in amount, in the same currency
    @Column(name = "fee", precision = 20, scale = 4)
    private BigDecimal fee;

    //Already included in amount, but often withheld in the instrument's currency
    @Column(name = "tax", precision = 20, scale = 4)
    private BigDecimal tax;

    @Size(min = 3, max = 3)
    @Column(name = "tax_currency", length = 3)
    private String taxCurrency;

    @NotNull
    @Column(name = "trade_date", nullable = false)
    private LocalDate transactionDate;

    //As printed by the broker, so only good for ordering trades within a day
    @Column(name = "trade_time")
    private LocalTime transactionTime;

    //Soft cancel - never delete transactions
    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public boolean isCancelled() {
        return cancelledAt != null;
    }

    public void moveTo(Instrument other) {
        if (originalInstrument == null) originalInstrument = instrument;
        instrument = other;
    }

    public void moveBack() {
        instrument = originalInstrument;
        originalInstrument = null;
    }

    public boolean isPurchase() {
        return transactionType == TransactionType.BUY || isMovedIn();
    }

    public boolean isMovedIn() {
        return transactionType == TransactionType.TRANSFER_IN;
    }

    public boolean isMovedOut() {
        return transactionType == TransactionType.TRANSFER_OUT;
    }

    //To or from another broker
    public boolean isMoved() {
        return isMovedIn() || isMovedOut();
    }

    //Anything that changes how many shares there are
    public boolean isTrade() {
        return isPurchase() || isMovedOut() || transactionType == TransactionType.SELL;
    }

    //PPK payments go straight into the fund, and shares from another broker were paid for there.
    //The purchase is then also the deposit, and there is never any cash. Shares that leave don't bring any either.
    //So it is when the broker's file has only trades, because where the money came from isn't known.
    //The interest of treasury bonds is paid straight to the user's bank account too.
    public boolean isPaidDirectly() {
        if (account.holdsBonds()) return isTrade() || transactionType == TransactionType.INTEREST;
        return isMoved() || isTrade() && (account.getAccountType() == AccountType.PPK || account.hasOnlyTrades());
    }

    public boolean isDeposit() {
        return transactionType == TransactionType.DEPOSIT || isPurchase() && isPaidDirectly();
    }

    public boolean isWithdrawal() {
        return transactionType == TransactionType.WITHDRAWAL || isMovedOut()
                || (transactionType == TransactionType.SELL || transactionType == TransactionType.INTEREST) && isPaidDirectly();
    }
}

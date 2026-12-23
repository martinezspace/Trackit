package com.trackit.bankaccountservice.connection;

import com.trackit.bankaccountservice.model.AccountType;
import com.trackit.bankaccountservice.model.TransactionDirection;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Where bank data comes from, so that another provider can be added without touching the rest.
 * Throws {@link ProviderException} when the provider or the bank refuses.
 */
public interface BankDataProvider {

    List<Bank> banks(String country);

    /** Where to send the user to log in at their bank and approve. */
    String start(Bank bank, String state, Instant consentUntil);

    /** Exchanges the code the bank sent back for a session. */
    Session finish(String code);

    /** Booked transactions only, from the day given, or as far back as the bank allows when it's null. */
    List<BankTransactionData> transactions(String accountRef, LocalDate from);

    Optional<Balance> balance(String accountRef);

    /** Ends the session, which also ends the consent at the bank where it can. */
    void end(String session);

    record Bank(String name, String country, String logo, Duration maximumConsent) {
    }

    record Session(String id, Instant consentUntil, List<Account> accounts) {
    }

    /**
     * @param ref   the provider's ID of the account, valid while the session is
     * @param name  what the bank calls the account, null when it doesn't say
     * @param owner whose account it is, null when the bank doesn't say
     */
    record Account(String ref, String iban, String name, String owner, String currency, AccountType type) {
    }

    /**
     * @param externalId stays the same each time the transaction is fetched
     * @param amount     always positive, with direction giving the sign
     */
    record BankTransactionData(String externalId, LocalDate bookedOn, LocalDate valueDate, BigDecimal amount,
                               TransactionDirection direction, String currency, String description,
                               String counterparty, String counterpartyAccount, BigDecimal balanceAfter) {
    }

    record Balance(BigDecimal amount, LocalDate on) {
    }
}

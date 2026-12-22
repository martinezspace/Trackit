package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.trackit.bankaccountservice.model.TransactionDirection.INBOUND;
import static com.trackit.bankaccountservice.model.TransactionDirection.OUTBOUND;
import static org.assertj.core.api.Assertions.assertThat;

class DepositsTest {

    private static final String DEPOSIT = "PL61109010140000071219812874";
    private static final String OTHER_DEPOSIT = "PL27114020040000300201355387";

    private final BankAccount main = account("PL10105000997603123456789123", "PLN");
    private final BankAccount savings = account("PL83101010230000261395100000", "PLN");
    private final List<Transaction> transactions = new ArrayList<>();

    @Test
    void find_countsADepositFromItsOpeningUntilTheMoneyIsBack() {
        Transaction opening = add(main, OUTBOUND, "30000", 1, "Santander online - Otwarcie lokaty - LOK#ABC1", DEPOSIT);
        add(main, INBOUND, "30245", 20, "PRZELEW KAPITAŁU Z LOKATY", DEPOSIT);

        Deposits.Deposit deposit = only();

        assertThat(deposit.opening()).isEqualTo(opening);
        assertThat(deposit.amountOn(day(1).minusDays(1))).isEqualByComparingTo("0");
        assertThat(deposit.amountOn(day(1))).isEqualByComparingTo("30000");
        assertThat(deposit.amountOn(day(19))).isEqualByComparingTo("30000");
        assertThat(deposit.amountOn(day(20))).isEqualByComparingTo("0");
    }

    @Test
    void find_matchesByTheAccountNumber_whateverTheBankWritesAndHoweverItWritesTheNumber() {
        add(main, OUTBOUND, "30000", 1, "Założenie lokaty", DEPOSIT);
        add(main, OUTBOUND, "30100", 2, "Założenie lokaty", OTHER_DEPOSIT);
        add(savings, INBOUND, "30150", 10, "Przelew", "61 1090 1014 0000 0712 1981 2874");

        assertThat(openOn(10)).containsExactly("30100");
    }

    @Test
    void find_matchesByAmount_whenTheBankGivesNoNumber() {
        add(main, OUTBOUND, "5000", 1, "Otwarcie lokaty", null);
        add(main, OUTBOUND, "20000", 2, "Otwarcie lokaty", null);
        add(main, INBOUND, "20180.50", 10, "Zwrot lokaty", null);

        assertThat(openOn(10)).containsExactly("5000");
    }

    @Test
    void find_keepsADepositOpen_whenOnlyInterestIsPaid() {
        add(main, OUTBOUND, "30000", 1, "Otwarcie lokaty", DEPOSIT);
        add(main, INBOUND, "120", 10, "Odsetki od lokaty", DEPOSIT);
        add(main, INBOUND, "120", 11, "Kapitalizacja odsetek lokaty", DEPOSIT);

        assertThat(openOn(12)).containsExactly("30000");
    }

    @Test
    void find_keepsTheRest_whenAPartIsTakenOut_andClosesOneEndedEarlyWithAFee() {
        add(main, OUTBOUND, "30000", 1, "Otwarcie lokaty", DEPOSIT);
        add(main, INBOUND, "10000", 5, "Wypłata z lokaty", DEPOSIT);
        assertThat(openOn(5)).containsExactly("20000");

        add(main, INBOUND, "19900", 9, "Zamknięcie lokaty", DEPOSIT);
        assertThat(openOn(9)).isEmpty();
    }

    @Test
    void find_handlesADepositRenewedOrCancelledOnTheSameDay() {
        add(main, OUTBOUND, "30000", 1, "Otwarcie lokaty", null);
        add(main, OUTBOUND, "30200", 10, "Otwarcie lokaty", null);
        add(main, INBOUND, "30200", 10, "Zwrot lokaty", null);
        assertThat(openOn(10)).containsExactly("30200");

        transactions.clear();
        add(main, OUTBOUND, "30000", 1, "Otwarcie lokaty", DEPOSIT);
        add(main, INBOUND, "30000", 1, "Zamknięcie lokaty", DEPOSIT);
        assertThat(openOn(1)).isEmpty();
    }

    @Test
    void find_ignoresMoneyThatIsStillOnAnotherOfTheUsersAccounts() {
        add(main, OUTBOUND, "1000", 1, "Na lokatę", savings.getIban());
        //The bank gave no number, but the same amount arrived
        add(main, OUTBOUND, "2000", 5, "Na lokatę", null);
        add(savings, INBOUND, "2000", 6, "Przelew", null);

        assertThat(openOn(7)).isEmpty();
    }

    @Test
    void find_ignoresOneTheUserFiledAsSpending_butNotAsAnOwnTransferOrInvesting() {
        add(main, OUTBOUND, "1000", 1, "Otwarcie lokaty", DEPOSIT).setCategory(category("HOUSING"));
        add(main, OUTBOUND, "2000", 1, "Otwarcie lokaty", null).setCategory(category("OWN_TRANSFER"));
        add(main, OUTBOUND, "3000", 1, "Otwarcie lokaty", null).setCategory(category("INVESTING"));

        assertThat(openOn(1)).containsExactly("2000", "3000");
    }

    @Test
    void find_ignoresOtherPayments_andWhatTheUserTypedIn() {
        add(main, OUTBOUND, "50", 1, "Opłata za zerwanie lokaty", null);
        add(main, OUTBOUND, "60", 1, "Podatek od odsetek lokaty", null);
        add(main, OUTBOUND, "700", 1, "Lokator, czynsz", null);
        add(main, OUTBOUND, "800", 1, "Deposit for the flat", null);
        add(main, OUTBOUND, "900", 1, "Otwarcie lokaty", null).setManual(true);

        assertThat(openOn(1)).isEmpty();
    }

    @Test
    void find_ignoresWhatHappenedAfterTheDayOfTheBalance_becauseTheAccountStillHasTheMoney() {
        main.setCurrentBalance(new BigDecimal("40000"));
        main.setBalanceUpdatedAt(day(3).atStartOfDay());
        add(main, OUTBOUND, "30000", 4, "Otwarcie lokaty", DEPOSIT);

        assertThat(openOn(5)).isEmpty();
    }

    private Deposits.Deposit only() {
        List<Deposits.Deposit> found = Deposits.find(transactions, List.of(main, savings));
        assertThat(found).hasSize(1);
        return found.getFirst();
    }

    private List<String> openOn(int day) {
        return Deposits.find(transactions, List.of(main, savings)).stream()
                .map(deposit -> deposit.amountOn(day(day)))
                .filter(amount -> amount.signum() > 0)
                .map(BigDecimal::toPlainString).toList();
    }

    private static LocalDate day(int day) {
        return LocalDate.of(2026, 10, day);
    }

    private static Category category(String code) {
        Category category = new Category();
        category.setCode(code);
        return category;
    }

    private static BankAccount account(String iban, String currency) {
        BankAccount account = new BankAccount();
        account.setId(UUID.randomUUID());
        account.setIban(iban);
        account.setCurrency(currency);
        return account;
    }

    private Transaction add(BankAccount account, TransactionDirection direction, String amount, int day,
                            String description, String number) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setDirection(direction);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setCurrency(account.getCurrency());
        transaction.setBookingDate(day(day));
        transaction.setDescription(description);
        transaction.setCounterpartyAccount(number);
        transactions.add(transaction);
        return transaction;
    }
}

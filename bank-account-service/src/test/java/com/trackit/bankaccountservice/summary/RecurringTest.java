package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.CategoryType;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.summary.Recurring.Found;
import com.trackit.bankaccountservice.summary.Recurring.Period;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RecurringTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);

    private final List<Transaction> transactions = new ArrayList<>();

    @Test
    void aMonthlySubscription_isFound_withWhenItIsPaidNext() {
        add("Netflix", "SUBSCRIPTIONS", "60.00", "2026-09-30", "2026-10-30", "2026-11-30");
        add("Shop", "SHOPPING", "10.00", "2026-12-19");

        assertThat(find()).singleElement().satisfies(found -> {
            assertThat(found.payee()).isEqualTo("Netflix");
            assertThat(found.period()).isEqualTo(Period.MONTH);
            assertThat(found.active()).isTrue();
            assertThat(found.next()).isEqualTo("2026-12-30");
            assertThat(found.before()).isNull();
        });
    }

    @Test
    void aNewPrice_isPartOfTheSameSubscription_andSaysWhatItWas() {
        add("Netflix", "SUBSCRIPTIONS", "49.00", "2026-06-30", "2026-07-30", "2026-08-30");
        add("Netflix", "SUBSCRIPTIONS", "60.00", "2026-09-30", "2026-10-30", "2026-11-30");

        assertThat(find()).singleElement().satisfies(found -> {
            assertThat(found.payments()).hasSize(6);
            assertThat(found.amount()).isEqualByComparingTo("60");
            assertThat(found.before()).isEqualByComparingTo("49");
            assertThat(found.changedOn()).isEqualTo("2026-09-30");
        });
    }

    //Charged in another currency, or a month skipped
    @Test
    void smallDifferences_andOneMissedPayment_changeNothing() {
        add("Tool", "SUBSCRIPTIONS", "74.89", "2026-07-09");
        add("Tool", "SUBSCRIPTIONS", "75.19", "2026-08-09");
        add("Tool", "SUBSCRIPTIONS", "77.90", "2026-10-09");
        add("Tool", "SUBSCRIPTIONS", "76.00", "2026-11-09", "2026-12-09");

        assertThat(find()).singleElement().satisfies(found -> {
            assertThat(found.payments()).hasSize(5);
            assertThat(found.before()).isNull();
        });
    }

    @Test
    void aBill_isFoundThoughItsAmountVaries_andCountsWithItsAverage() {
        add("Power", "BILLS", "100.00", "2026-06-10", "2026-08-10");
        add("Power", "BILLS", "180.00", "2026-10-10");
        add("Rent", "HOUSING", "2000.00", "2026-10-01", "2026-11-01", "2026-12-01");
        add("Water", "BILLS", "80.00", "2026-10-05");
        add("Water", "BILLS", "120.00", "2026-11-05", "2026-12-05");

        assertThat(find()).extracting(Found::payee).containsExactlyInAnyOrder("Rent", "Water");
        assertThat(find()).filteredOn(each -> each.payee().equals("Water")).singleElement()
                .satisfies(water -> assertThat(water.amount()).isEqualByComparingTo("106.67"));
    }

    @Test
    void yearlyWeeklyAndQuarterlyPayments_areFound() {
        add("Domain", "SUBSCRIPTIONS", "55.00", "2025-03-01", "2026-03-02");
        add("Class", "HEALTH", "40.00", "2026-11-25", "2026-12-02", "2026-12-09", "2026-12-16");
        add("Insurance", "BILLS", "300.00", "2026-05-15", "2026-08-15", "2026-11-15");

        assertThat(find()).extracting(Found::payee, Found::period).containsExactlyInAnyOrder(
                org.assertj.core.groups.Tuple.tuple("Domain", Period.YEAR), org.assertj.core.groups.Tuple.tuple("Class", Period.WEEK),
                org.assertj.core.groups.Tuple.tuple("Insurance", Period.QUARTER));
    }

    //Two subscriptions at one shop, as at an app store
    @Test
    void differentPricesAtOnePayee_areDifferentSubscriptions() {
        add("Store", "SUBSCRIPTIONS", "4.99", "2026-10-03", "2026-11-03", "2026-12-03");
        add("Store", "SUBSCRIPTIONS", "49.99", "2026-10-12", "2026-11-12", "2026-12-12");
        add("Store", "SUBSCRIPTIONS", "229.99", "2026-11-20");

        assertThat(find()).extracting(each -> each.amount().toPlainString()).containsExactlyInAnyOrder("4.99", "49.99");
    }

    @Test
    void aHabit_isntRecurring_evenWhenSomeVisitsAreAMonthApart() {
        for (int day = 0; day < 120; day += 5) add("Bus", "TRANSPORT", "20.00", TODAY.minusDays(day).toString());
        add("Pizza", "EATING_OUT", "40.00", "2026-10-01", "2026-11-01", "2026-12-01");
        add("Clothes", "SHOPPING", "120.00", "2026-10-02");
        add("Clothes", "SHOPPING", "95.00", "2026-11-03");
        add("Clothes", "SHOPPING", "130.00", "2026-12-04");
        //Each a bit later than a month after the one before
        add("Game", "ENTERTAINMENT", "99.99", "2026-09-01", "2026-10-06", "2026-11-11", "2026-12-16");
        //The same ticket every Saturday for a while, by someone who also rides on other days
        add("Tram", "TRANSPORT", "25.00", "2026-06-27", "2026-07-04", "2026-07-11", "2026-07-18");
        add("Tram", "TRANSPORT", "25.00", "2026-01-05", "2026-01-22", "2026-09-10", "2026-10-29");
        //Always the same day, among many other things bought there
        add("Games", "ENTERTAINMENT", "49.99", "2026-10-02", "2026-11-02", "2026-12-02");
        add("Games", "ENTERTAINMENT", "199.99", "2026-10-09", "2026-11-20");
        add("Myself", "OWN_TRANSFER", "500.00", "2026-10-01", "2026-11-01", "2026-12-01");

        assertThat(find()).isEmpty();
    }

    @Test
    void aPriceThatRoseALot_startsANewOne_andTheOldOneEnds() {
        add("Gym", "HEALTH", "80.00", "2026-04-01", "2026-05-01", "2026-06-01", "2026-07-01", "2026-08-01", "2026-09-01");
        add("Gym", "HEALTH", "140.00", "2026-10-01", "2026-11-01", "2026-12-01");

        assertThat(find()).extracting(each -> each.amount().intValue(), Found::active).containsExactly(
                org.assertj.core.groups.Tuple.tuple(140, true), org.assertj.core.groups.Tuple.tuple(80, false));
    }

    @Test
    void aSubscriptionThatWasPaidUnderAnotherName_isCarriedOn() {
        add("CLAUDE.AI SUBSCRIPTION", "SUBSCRIPTIONS", "22.14", "2026-03-26", "2026-04-26", "2026-05-26");
        add("ANTHROPIC* CLAUDE", "SUBSCRIPTIONS", "22.14", "2026-06-26", "2026-07-26", "2026-08-26");

        assertThat(find()).singleElement().satisfies(found -> {
            assertThat(found.payee()).isEqualTo("ANTHROPIC* CLAUDE");
            assertThat(found.payments()).hasSize(6);
        });
    }

    @Test
    void oneNoLongerPaid_hasEnded_andIsForgottenAfterAYear() {
        add("Gym", "HEALTH", "99.00", "2026-05-01", "2026-06-01", "2026-07-01");
        add("Old", "SUBSCRIPTIONS", "30.00", "2025-06-01", "2025-07-01", "2025-08-01");
        add("Shop", "SHOPPING", "10.00", "2026-12-19");

        assertThat(find()).singleElement().satisfies(found -> {
            assertThat(found.payee()).isEqualTo("Gym");
            assertThat(found.active()).isFalse();
        });
    }

    //The bank stopped updating in July, so nobody knows whether it's still paid
    @Test
    void nothingHasEnded_becauseNewerTransactionsAreMissing() {
        add("Gym", "HEALTH", "99.00", "2026-05-01", "2026-06-01", "2026-07-01");

        assertThat(find()).singleElement().satisfies(found -> assertThat(found.active()).isTrue());
    }

    private List<Found> find() {
        return Recurring.find(transactions, TODAY);
    }

    private void add(String payee, String code, String amount, String... days) {
        Category category = new Category();
        category.setCode(code);
        category.setType(CategoryType.DEBIT);
        for (String day : days) {
            Transaction transaction = new Transaction();
            transaction.setId(UUID.randomUUID());
            transaction.setDirection(TransactionDirection.OUTBOUND);
            transaction.setPayee(payee);
            transaction.setAmount(new BigDecimal(amount));
            transaction.setCurrency("PLN");
            transaction.setBookingDate(LocalDate.parse(day));
            transaction.setCategory(category);
            transactions.add(transaction);
        }
    }
}

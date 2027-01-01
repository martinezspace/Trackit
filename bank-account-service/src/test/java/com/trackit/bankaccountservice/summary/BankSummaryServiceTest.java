package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.SystemCategory;
import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO;
import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO.SummaryFlowResponseDTO;
import com.trackit.bankaccountservice.dto.SpendingDaysResponseDTO.SpendingDayResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.trackit.bankaccountservice.model.TransactionDirection.INBOUND;
import static com.trackit.bankaccountservice.model.TransactionDirection.OUTBOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({BankSummaryService.class, FlowReader.class})
class BankSummaryServiceTest {

    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 31);

    @Autowired private BankSummaryService service;
    @Autowired private BankAccountRepository accountRepository;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private CategoryRepository categoryRepository;
    @MockitoBean private RatesClient ratesClient;

    private final UUID userId = UUID.randomUUID();

    @Test
    void summary_addsUpEachMonthByCategoryAndKind_withoutAskingForRates_whenEverythingIsInPln() {
        BankAccount main = account("PLN", "1000.00");
        transaction(main, OUTBOUND, "50.00", LocalDate.of(2026, 12, 2), SystemCategory.GROCERIES);
        transaction(main, OUTBOUND, "30.00", LocalDate.of(2026, 12, 9), SystemCategory.GROCERIES);
        transaction(main, OUTBOUND, "20.00", LocalDate.of(2026, 11, 9), SystemCategory.GROCERIES);
        transaction(main, INBOUND, "9000.00", LocalDate.of(2026, 12, 10), SystemCategory.SALARY);
        transaction(main, OUTBOUND, "500.00", LocalDate.of(2026, 12, 11), SystemCategory.OWN_TRANSFER);
        transaction(main, OUTBOUND, "12.00", LocalDate.of(2026, 12, 12), null);
        //Outside the period
        transaction(main, OUTBOUND, "99.00", LocalDate.of(2026, 10, 31), SystemCategory.GROCERIES);

        BankSummaryResponseDTO result = service.summary(userId, List.of(), FROM, TO, "PLN", false);

        assertThat(result.getBalance()).isEqualTo("1000.00");
        assertThat(result.getFirstDate()).isEqualTo("2026-10-31");
        assertThat(result.getFlows()).extracting(SummaryFlowResponseDTO::getMonth, SummaryFlowResponseDTO::getKind, SummaryFlowResponseDTO::getDirection, SummaryFlowResponseDTO::getAmount,
                        SummaryFlowResponseDTO::getCount)
                .containsExactlyInAnyOrder(
                        tuple("2026-11", "SPENDING", "OUTBOUND", "20.00", 1),
                        tuple("2026-12", "SPENDING", "OUTBOUND", "80.00", 2),
                        tuple("2026-12", "INCOME", "INBOUND", "9000.00", 1),
                        tuple("2026-12", "TRANSFER", "OUTBOUND", "500.00", 1),
                        tuple("2026-12", "SPENDING", "OUTBOUND", "12.00", 1));
        verify(ratesClient, never()).since(any());
    }

    @Test
    void summary_convertsEachAmountAtTheRateOfItsDay_andBalancesAtTodaysRate() {
        BankAccount euro = account("EUR", "100.00");
        transaction(euro, OUTBOUND, "10.00", LocalDate.of(2026, 12, 2), SystemCategory.EATING_OUT);
        transaction(euro, OUTBOUND, "10.00", LocalDate.of(2026, 12, 20), SystemCategory.EATING_OUT);
        when(ratesClient.since(any())).thenReturn(new Rates(List.of(
                new Rates.Rate("EUR", LocalDate.of(2026, 12, 1), new BigDecimal("4.20")),
                new Rates.Rate("EUR", LocalDate.of(2026, 12, 15), new BigDecimal("4.30")))));

        BankSummaryResponseDTO result = service.summary(userId, List.of(euro.getId()), FROM, TO, "PLN", false);

        assertThat(result.getCurrency()).isEqualTo("PLN");
        assertThat(result.getBalance()).isEqualTo("430.00");
        assertThat(result.getFlows()).extracting(SummaryFlowResponseDTO::getAmount).containsExactly("85.00");
    }

    @Test
    void summary_leavesAmountsUnknown_whenARateIsMissing() {
        account("PLN", "1000.00");
        BankAccount euro = account("EUR", "100.00");
        transaction(euro, OUTBOUND, "10.00", LocalDate.of(2026, 12, 2), SystemCategory.EATING_OUT);
        when(ratesClient.since(any())).thenReturn(Rates.none());

        BankSummaryResponseDTO result = service.summary(userId, List.of(), FROM, TO, "PLN", false);

        assertThat(result.getBalance()).isNull();
        assertThat(result.getFlows()).extracting(SummaryFlowResponseDTO::getAmount).containsExactly((String) null);
    }

    @Test
    void summary_throwsException_whenAnAccountIsAnotherUsers() {
        BankAccount someoneElses = new BankAccount();
        someoneElses.setUserId(UUID.randomUUID());
        someoneElses.setName("Theirs");
        someoneElses.setCurrency("PLN");
        accountRepository.save(someoneElses);

        assertThatThrownBy(() -> service.summary(userId, List.of(someoneElses.getId()), FROM, TO, "PLN", false))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void summary_leavesOutPersonalTransactions_onlyWhenAsked() {
        BankAccount main = account("PLN", "1000.00");
        transaction(main, OUTBOUND, "50.00", LocalDate.of(2026, 12, 2), SystemCategory.GROCERIES);
        transaction(main, OUTBOUND, "300.00", LocalDate.of(2026, 12, 3), SystemCategory.GROCERIES);
        Transaction gift = transactionRepository.findByUserId(userId).stream()
                .filter(each -> each.getAmount().compareTo(new BigDecimal("300")) == 0).findFirst().orElseThrow();
        gift.setHousehold(false);
        transactionRepository.saveAndFlush(gift);

        assertThat(service.summary(userId, List.of(), FROM, TO, "PLN", true).getFlows())
                .extracting(SummaryFlowResponseDTO::getAmount, SummaryFlowResponseDTO::getCount)
                .containsExactly(tuple("50.00", 1));
        assertThat(service.summary(userId, List.of(), FROM, TO, "PLN", false).getFlows())
                .extracting(SummaryFlowResponseDTO::getAmount, SummaryFlowResponseDTO::getCount)
                .containsExactly(tuple("350.00", 2));
    }

    @Test
    void summary_countsMoneyReceivedInASpendingCategoryAsLessSpending() {
        BankAccount main = account("PLN", "1000.00");
        transaction(main, OUTBOUND, "300.00", LocalDate.of(2026, 12, 2), SystemCategory.TRAVEL);
        transaction(main, INBOUND, "100.00", LocalDate.of(2026, 12, 3), SystemCategory.TRAVEL);
        transaction(main, OUTBOUND, "60.00", LocalDate.of(2026, 12, 4), SystemCategory.FAMILY_FRIENDS);
        transaction(main, INBOUND, "40.00", LocalDate.of(2026, 12, 4), SystemCategory.FAMILY_FRIENDS);
        transaction(main, INBOUND, "25.00", LocalDate.of(2026, 12, 5), SystemCategory.OTHER_INCOME);
        transaction(main, INBOUND, "15.00", LocalDate.of(2026, 12, 6), null);

        assertThat(flowsOf(List.of(), false)).containsExactlyInAnyOrder(
                tuple("2026-12", "SPENDING", "OUTBOUND", "300.00", 1),
                tuple("2026-12", "SPENDING", "INBOUND", "-100.00", 1),
                tuple("2026-12", "SPENDING", "OUTBOUND", "60.00", 1),
                tuple("2026-12", "SPENDING", "INBOUND", "-40.00", 1),
                tuple("2026-12", "INCOME", "INBOUND", "25.00", 1),
                tuple("2026-12", "INCOME", "INBOUND", "15.00", 1));
    }

    //More came back than was spent, because the expense was in another month
    @Test
    void summary_neverLowersACategoryBelowNothingSpent_andCountsTheRestAsIncome() {
        BankAccount main = account("PLN", "0");
        transaction(main, INBOUND, "8000.00", LocalDate.of(2026, 12, 1), SystemCategory.SALARY);
        transaction(main, OUTBOUND, "60.00", LocalDate.of(2026, 12, 2), SystemCategory.OTHER_SPENDING);
        transaction(main, INBOUND, "3500.00", LocalDate.of(2026, 12, 3), SystemCategory.OTHER_SPENDING);
        transaction(main, INBOUND, "50.00", LocalDate.of(2026, 12, 4), SystemCategory.FAMILY_FRIENDS);

        BankSummaryResponseDTO result = service.summary(userId, List.of(), FROM, TO, "PLN", false);

        assertThat(result.getFlows()).extracting(SummaryFlowResponseDTO::getKind, SummaryFlowResponseDTO::getDirection,
                        SummaryFlowResponseDTO::getAmount, SummaryFlowResponseDTO::getCount)
                .containsExactlyInAnyOrder(tuple("INCOME", "INBOUND", "8000.00", 1),
                        tuple("SPENDING", "OUTBOUND", "60.00", 1), tuple("SPENDING", "INBOUND", "-60.00", 1),
                        tuple("INCOME", "INBOUND", "3440.00", 0), tuple("INCOME", "INBOUND", "50.00", 1));
    }

    //Friends paid a share of a house in euros: before the period, on another account, and in złoty
    @Test
    void summary_takesWhatWasPaidBackOffTheExpense_inItsMonthAndCategory() {
        BankAccount euro = account("EUR", "0.00");
        BankAccount main = account("PLN", "0.00");
        Transaction house = transaction(euro, OUTBOUND, "1000.00", LocalDate.of(2026, 11, 20), SystemCategory.TRAVEL);
        repays(transaction(main, INBOUND, "1500.00", LocalDate.of(2026, 10, 1), null), house);
        repays(transaction(euro, INBOUND, "100.00", LocalDate.of(2026, 12, 10), SystemCategory.OTHER_INCOME), house);
        when(ratesClient.since(LocalDate.of(2026, 9, 24))).thenReturn(new Rates(List.of(
                new Rates.Rate("EUR", LocalDate.of(2026, 9, 30), new BigDecimal("4.00")),
                new Rates.Rate("EUR", LocalDate.of(2026, 12, 9), new BigDecimal("4.50")))));

        assertThat(flowsOf(List.of(), false)).containsExactlyInAnyOrder(
                tuple("2026-11", "SPENDING", "OUTBOUND", "4000.00", 1),
                tuple("2026-11", "SPENDING", "INBOUND", "-1950.00", 0));
        //Also with only the account that paid
        assertThat(flowsOf(List.of(euro.getId()), false)).extracting(each -> each.toList().get(3))
                .containsExactlyInAnyOrder("4000.00", "-1950.00");
        //And nothing on the account it came to, or it would count twice
        assertThat(flowsOf(List.of(main.getId()), false)).isEmpty();
    }

    @Test
    void summary_showsAPartnerOnlyWhatWasPaidBackToSharedAccounts_andNotPersonal() {
        BankAccount shared = account("PLN", "0.00");
        BankAccount other = account("PLN", "0.00");
        Transaction house = transaction(shared, OUTBOUND, "1000.00", LocalDate.of(2026, 12, 1), SystemCategory.TRAVEL);
        repays(transaction(shared, INBOUND, "100.00", LocalDate.of(2026, 12, 2), null), house);
        repays(transaction(other, INBOUND, "200.00", LocalDate.of(2026, 12, 2), null), house);
        Transaction personal = transaction(shared, INBOUND, "300.00", LocalDate.of(2026, 12, 2), null);
        personal.setHousehold(false);
        repays(personal, house);

        assertThat(flowsOf(List.of(shared.getId()), true)).containsExactlyInAnyOrder(
                tuple("2026-12", "SPENDING", "OUTBOUND", "1000.00", 1),
                tuple("2026-12", "SPENDING", "INBOUND", "-100.00", 0));
    }

    @Test
    void summary_countsMoneyByItself_whenWhatItPaidBackIsNoLongerSpending() {
        BankAccount main = account("PLN", "0.00");
        Transaction moved = transaction(main, OUTBOUND, "1000.00", LocalDate.of(2026, 12, 1), SystemCategory.OWN_TRANSFER);
        repays(transaction(main, INBOUND, "100.00", LocalDate.of(2026, 12, 2), null), moved);

        assertThat(flowsOf(List.of(), false)).containsExactlyInAnyOrder(
                tuple("2026-12", "TRANSFER", "OUTBOUND", "1000.00", 1),
                tuple("2026-12", "INCOME", "INBOUND", "100.00", 1));
    }

    @Test
    void days_addUpSpending_andEndAtWhatTheSummaryGives() {
        BankAccount main = account("PLN", "0.00");
        transaction(main, OUTBOUND, "50.00", LocalDate.of(2026, 11, 29), SystemCategory.GROCERIES);
        transaction(main, OUTBOUND, "30.00", LocalDate.of(2026, 12, 2), SystemCategory.GROCERIES);
        transaction(main, INBOUND, "100.00", LocalDate.of(2026, 12, 3), SystemCategory.GROCERIES);
        transaction(main, OUTBOUND, "20.00", LocalDate.of(2026, 12, 4), null);
        transaction(main, OUTBOUND, "500.00", LocalDate.of(2026, 12, 4), SystemCategory.OWN_TRANSFER);
        LocalDate from = LocalDate.of(2026, 11, 28);
        LocalDate to = LocalDate.of(2026, 12, 5);

        assertThat(service.days(userId, List.of(), from, to, "PLN", false).days())
                .extracting(SpendingDayResponseDTO::date, SpendingDayResponseDTO::spent)
                .containsExactly(tuple("2026-11-28", "0.00"), tuple("2026-11-29", "50.00"), tuple("2026-11-30", "50.00"),
                        tuple("2026-12-01", "50.00"), tuple("2026-12-02", "80.00"),
                        //More came back than was spent in December, which leaves November as it was
                        tuple("2026-12-03", "50.00"), tuple("2026-12-04", "70.00"), tuple("2026-12-05", "70.00"));
        assertThat(service.summary(userId, List.of(), from, to, "PLN", false).getFlows().stream()
                .filter(flow -> flow.getKind().equals("SPENDING")).map(flow -> new BigDecimal(flow.getAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo("70.00");
    }

    @Test
    void days_areUnknown_fromTheFirstAmountWithoutARate() {
        transaction(account("PLN", "0.00"), OUTBOUND, "10.00", LocalDate.of(2026, 12, 1), SystemCategory.GROCERIES);
        transaction(account("EUR", "0.00"), OUTBOUND, "10.00", LocalDate.of(2026, 12, 2), SystemCategory.GROCERIES);
        when(ratesClient.since(any())).thenReturn(Rates.none());

        assertThat(service.days(userId, List.of(), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3), "PLN", false).days())
                .extracting(SpendingDayResponseDTO::spent).containsExactly("10.00", null, null);
    }

    @Test
    void days_refuseAPeriodThatIsTooLongOrBackwards() {
        assertThatThrownBy(() -> service.days(userId, List.of(), LocalDate.of(1990, 1, 1), TO, "PLN", false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.days(userId, List.of(), TO, FROM, "PLN", false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void repays(Transaction payment, Transaction expense) {
        payment.setRepays(expense);
        transactionRepository.saveAndFlush(payment);
    }

    private List<org.assertj.core.groups.Tuple> flowsOf(List<UUID> accountIds, boolean withoutPersonal) {
        return service.summary(userId, accountIds, FROM, TO, "PLN", withoutPersonal).getFlows().stream()
                .map(flow -> tuple(flow.getMonth(), flow.getKind(), flow.getDirection(), flow.getAmount(), flow.getCount()))
                .toList();
    }

    @Test
    void summary_refusesOtherCurrencies() {
        assertThatThrownBy(() -> service.summary(userId, List.of(), FROM, TO, "GBP", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Amounts can be shown in PLN, EUR or USD");
    }

    private BankAccount account(String currency, String balance) {
        BankAccount account = new BankAccount();
        account.setUserId(userId);
        account.setName("Account");
        account.setCurrency(currency);
        account.setCurrentBalance(new BigDecimal(balance));
        return accountRepository.save(account);
    }

    private Transaction transaction(BankAccount account, TransactionDirection direction, String amount, LocalDate day,
                             SystemCategory category) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setUserId(userId);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDirection(direction);
        transaction.setCurrency(account.getCurrency());
        transaction.setBookingDate(day);
        Category found = category == null ? null : categoryRepository.findByCodeIsNotNull().stream()
                .filter(each -> each.getCode().equals(category.name())).findFirst().orElseThrow();
        transaction.setCategory(found);
        transaction.setCategorizationStatus(found == null ? CategorizationStatus.UNCATEGORIZED : CategorizationStatus.AUTO);
        return transactionRepository.save(transaction);
    }
}

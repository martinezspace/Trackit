package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.SystemCategory;
import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO;
import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO.SummaryFlowResponseDTO;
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
@Import(BankSummaryService.class)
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

    private void transaction(BankAccount account, TransactionDirection direction, String amount, LocalDate day,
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
        transactionRepository.save(transaction);
    }
}

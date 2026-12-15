package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.AccountFlowResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.mapper.HoldingMapper;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.DEPOSIT;
import static com.trackit.investmentservice.model.TransactionType.DIVIDEND;
import static com.trackit.investmentservice.model.TransactionType.FEE;
import static com.trackit.investmentservice.model.TransactionType.INTEREST;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static com.trackit.investmentservice.model.TransactionType.TAX;
import static com.trackit.investmentservice.model.TransactionType.WITHDRAWAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({AccountFlowService.class, HoldingService.class, HoldingMapper.class})
class AccountFlowServiceTest {

    @Autowired
    private AccountFlowService accountFlowService;
    @Autowired
    private HoldingService holdingService;
    @Autowired
    private InvestmentAccountRepository accountRepository;
    @Autowired
    private InstrumentRepository instrumentRepository;
    @Autowired
    private InvestmentTransactionRepository transactionRepository;

    @MockitoBean
    private FxRateService fxRateService;

    private final UUID userId = UUID.randomUUID();
    private InvestmentAccount account;
    private Instrument share;

    @BeforeEach
    void setUp() {
        account = new InvestmentAccount();
        account.setUserId(userId);
        account.setAccountType(AccountType.BROKERAGE);
        account.setBrokerName("XTB");
        account.setCurrency("PLN");
        accountRepository.save(account);

        share = new Instrument();
        share.setName("Share");
        share.setInstrumentType(InstrumentType.STOCK);
        share.addListing("SHR", null, "PLN");
        instrumentRepository.save(share);
        rates();
    }

    @Test
    void getFlows_addsUpEachDay() {
        add(DEPOSIT, 1, "1000");
        add(DEPOSIT, 1, "500");
        add(WITHDRAWAL, 2, "200");
        add(INTEREST, 2, "3");
        add(FEE, 2, "5");
        add(TAX, 2, "1");

        List<AccountFlowResponseDTO> days = flows();

        assertThat(days).extracting(AccountFlowResponseDTO::getDate).containsExactly("2026-01-01", "2026-01-02");
        assertThat(days.get(0).getDeposits()).isEqualTo("1500.00");
        assertThat(days.get(0).getWithdrawals()).isEqualTo("0.00");
        assertThat(days.get(1).getWithdrawals()).isEqualTo("200.00");
        assertThat(days.get(1).getInterest()).isEqualTo("3.00");
        assertThat(days.get(1).getFees()).isEqualTo("5.00");
        assertThat(days.get(1).getTaxes()).isEqualTo("1.00");
    }

    //XTB has a separate row for the tax, Trading 212 only a column
    @Test
    void getFlows_givesDividendsBeforeTax_howeverTheBrokerReportsIt() {
        rates(rate("USD", "4.00"));
        add(DIVIDEND, 2, "100");
        add(TAX, 2, "15");
        InvestmentTransaction net = add(DIVIDEND, 3, "85");
        net.setTax(new BigDecimal("3.75"));
        net.setTaxCurrency("USD");

        assertThat(flows()).allSatisfy(day -> {
            assertThat(day.getDividends()).isEqualTo("100.00");
            assertThat(day.getTaxes()).isEqualTo("15.00");
        });
    }

    @Test
    void getFlows_includesProfitAndFeesOfTrades() {
        trade(BUY, 1, "10", "600");
        trade(SELL, 5, "5", "349").setFee(new BigDecimal("1"));

        List<AccountFlowResponseDTO> days = flows();

        //The purchase only turned money into shares
        assertThat(days).hasSize(1);
        assertThat(days.get(0).getDate()).isEqualTo("2026-01-05");
        assertThat(days.get(0).getRealizedProfit()).isEqualTo("49.00");
        assertThat(days.get(0).getFees()).isEqualTo("1.00");
        assertThat(days.get(0).getDeposits()).isEqualTo("0.00");
    }

    @Test
    void getFlows_countsPpkPaymentsAsDeposits() {
        account.setAccountType(AccountType.PPK);
        trade(BUY, 1, "10", "600");

        assertThat(flows()).singleElement().extracting(AccountFlowResponseDTO::getDeposits).isEqualTo("600.00");
    }

    @Test
    void getFlows_convertsToTheAccountCurrency() {
        rates(rate("EUR", "4.00"));
        add(DEPOSIT, 2, "100").setCurrency("EUR");
        add(DEPOSIT, 3, "100").setCurrency("CHF");

        assertThat(flows()).extracting(AccountFlowResponseDTO::getDeposits).containsExactly("400.00", null);
    }

    @Test
    void getFlows_leavesOutCancelledTransactions() {
        add(DEPOSIT, 1, "1000").setCancelledAt(Instant.now());

        assertThat(flows()).isEmpty();
    }

    @Test
    void getFlows_throwsException_whenAccountBelongsToSomeoneElse() {
        assertThatThrownBy(() -> accountFlowService.getFlows(account.getId(), UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private List<AccountFlowResponseDTO> flows() {
        holdingService.recalculateHoldings(account.getId());
        return accountFlowService.getFlows(account.getId(), userId);
    }

    private void rates(FxRate... rates) {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(rates), LocalDate.of(2026, 1, 31)));
    }

    private static FxRate rate(String currency, String plnRate) {
        return new FxRate(currency, LocalDate.of(2025, 12, 31), new BigDecimal(plnRate));
    }

    private InvestmentTransaction add(TransactionType type, int day, String amount) {
        return transactionRepository.save(transaction(type, day, amount));
    }

    private InvestmentTransaction transaction(TransactionType type, int day, String amount) {
        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(account);
        transaction.setTransactionType(type);
        transaction.setTransactionDate(LocalDate.of(2026, 1, day));
        transaction.setAmount(new BigDecimal(amount));
        transaction.setCurrency("PLN");
        return transaction;
    }

    private InvestmentTransaction trade(TransactionType type, int day, String quantity, String amount) {
        InvestmentTransaction transaction = transaction(type, day, amount);
        transaction.setInstrument(share);
        transaction.setQuantity(new BigDecimal(quantity));
        return transactionRepository.save(transaction);
    }
}

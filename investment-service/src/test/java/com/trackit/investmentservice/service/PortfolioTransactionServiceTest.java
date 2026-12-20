package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.PortfolioTransactionResponseDTO;
import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.DEPOSIT;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({PortfolioTransactionService.class, AccountHistoryLoader.class, AccountHistoryService.class})
class PortfolioTransactionServiceTest {

    @TestConfiguration
    static class OnTenthOfJanuary {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-01-10T12:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private PortfolioTransactionService service;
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
        when(fxRateService.load(any())).thenReturn(new FxRates(
                List.of(new FxRate("EUR", LocalDate.of(2026, 1, 1), new BigDecimal("4"))), LocalDate.of(2026, 1, 31)));
        account = account(userId);
        share = new Instrument();
        share.setName("Share");
        share.setInstrumentType(InstrumentType.STOCK);
        share.addListing("SHR", null, "EUR");
        instrumentRepository.save(share);
        transaction(account, null, DEPOSIT, 2, "100");
        transaction(account, share, BUY, 3, "60");
        transaction(account, share, SELL, 5, "70");
    }

    @Test
    void getTransactions_listsEverything_alsoOfWhatWasSold() {
        assertThat(service.getTransactions(userId, List.of(), null, null, "PLN"))
                .extracting(PortfolioTransactionResponseDTO::getType, PortfolioTransactionResponseDTO::getInstrumentName,
                        PortfolioTransactionResponseDTO::getAmount, PortfolioTransactionResponseDTO::getConvertedAmount)
                .containsExactly(tuple("SELL", "Share", "70.00", "280.00"), tuple("BUY", "Share", "60.00", "240.00"),
                        tuple("DEPOSIT", null, "100.00", "400.00"));
    }

    @Test
    void getTransactions_coversTheSameDaysAsThePortfolio() {
        assertThat(service.getTransactions(userId, List.of(), LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 4), "PLN"))
                .extracting(PortfolioTransactionResponseDTO::getType).containsExactly("BUY");
    }

    @Test
    void getTransactions_leavesOutCancelledOnesAndOtherPeople() {
        InvestmentTransaction cancelled = transaction(account, share, BUY, 6, "10");
        cancelled.setCancelledAt(Instant.now());
        transaction(account(UUID.randomUUID()), share, BUY, 6, "10");

        assertThat(service.getTransactions(userId, List.of(), null, null, "PLN")).hasSize(3);
    }

    private InvestmentAccount account(UUID owner) {
        InvestmentAccount created = new InvestmentAccount();
        created.setUserId(owner);
        created.setAccountType(AccountType.BROKERAGE);
        created.setBrokerName("XTB");
        created.setCurrency("EUR");
        return accountRepository.saveAndFlush(created);
    }

    private InvestmentTransaction transaction(InvestmentAccount on, Instrument instrument, TransactionType type, int day,
                                              String amount) {
        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(on);
        transaction.setInstrument(instrument);
        transaction.setTransactionType(type);
        transaction.setTransactionDate(LocalDate.of(2026, 1, day));
        if (instrument != null) transaction.setQuantity(BigDecimal.ONE);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setCurrency("EUR");
        return transactionRepository.save(transaction);
    }
}

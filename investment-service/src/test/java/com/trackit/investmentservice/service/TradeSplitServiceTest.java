package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.SplitShareResponseDTO;
import com.trackit.investmentservice.dto.TradeResponseDTO;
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
import static com.trackit.investmentservice.model.TransactionType.DIVIDEND;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({TradeSplitService.class, AccountHistoryLoader.class, AccountHistoryService.class, HoldingService.class,
        HoldingMapper.class})
class TradeSplitServiceTest {

    @TestConfiguration
    static class OnTenthOfJanuary {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-01-10T12:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired private TradeSplitService service;
    @Autowired private InvestmentAccountRepository accountRepository;
    @Autowired private InstrumentRepository instrumentRepository;
    @Autowired private InvestmentTransactionRepository transactionRepository;
    @Autowired private HoldingService holdingService;
    @MockitoBean private FxRateService fxRateService;

    private final UUID userId = UUID.randomUUID();
    private InvestmentAccount account;
    private Instrument apple;
    private Instrument vanguard;

    @BeforeEach
    void setUp() {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(), LocalDate.of(2026, 1, 31)));
        account = account(userId);
        apple = instrument("Apple", "AAPL");
        vanguard = instrument("Vanguard", "VWCE");
        transaction(account, null, DEPOSIT, 2, null, "1000");
        transaction(account, apple, BUY, 3, "2", "200");
        transaction(account, vanguard, BUY, 5, "1", "300");
        transaction(account, apple, DIVIDEND, 6, null, "5");
        transaction(account, apple, SELL, 7, "2", "200");
        holdingService.recalculateHoldings(account.getId());
    }

    @Test
    void recentTrades_giveTheSharesBeforeAndAfter_newestFirst() {
        List<TradeResponseDTO> trades = service.recentTrades(userId, LocalDate.of(2026, 1, 4));

        assertThat(trades).extracting(TradeResponseDTO::type, TradeResponseDTO::instrumentName,
                        TradeResponseDTO::percentBefore, TradeResponseDTO::percentAfter)
                .containsExactly(tuple("SELL", "Apple", "19.9", "0.0"), tuple("BUY", "Vanguard", "0.0", "30.0"));
        TradeResponseDTO bought = trades.getLast();
        assertThat(bought.quantity()).isEqualTo("1");
        assertThat(bought.after()).extracting(SplitShareResponseDTO::ticker, SplitShareResponseDTO::percent)
                .containsExactly(tuple("VWCE", "30.0"), tuple("AAPL", "20.0"));
        assertThat(bought.cashAfter()).isEqualTo("50.0");
        assertThat(bought.before()).extracting(SplitShareResponseDTO::ticker).containsExactly("AAPL");
    }

    @Test
    void recentTrades_leaveOutCancelledOnesAndOtherPeoplesAndOlderOnes() {
        InvestmentTransaction cancelled = transaction(account, apple, BUY, 9, "1", "100");
        cancelled.setCancelledAt(Instant.now());
        transaction(account(UUID.randomUUID()), apple, BUY, 9, "1", "100");
        holdingService.recalculateHoldings(account.getId());

        assertThat(service.recentTrades(userId, LocalDate.of(2026, 1, 6))).extracting(TradeResponseDTO::date)
                .containsExactly("2026-01-07");
    }

    @Test
    void recentTrades_mergeTheDaysPartsOfOneTrade_inOneAccount_withAnIdThatStaysTheSame() {
        String before = service.recentTrades(userId, LocalDate.of(2026, 1, 7)).getFirst().id();
        //XTB sells the whole shares and the fraction as two rows
        transaction(account, apple, SELL, 7, "0.5", "50");
        holdingService.recalculateHoldings(account.getId());

        List<TradeResponseDTO> trades = service.recentTrades(userId, LocalDate.of(2026, 1, 7));

        assertThat(trades).extracting(TradeResponseDTO::type, TradeResponseDTO::quantity)
                .containsExactly(tuple("SELL", "2.5"));
        assertThat(trades.getFirst().id()).isEqualTo(before);
    }

    @Test
    void recentTrades_areOfTheirOwnAccount_eachOnItsOwn() {
        InvestmentAccount other = account(userId);
        transaction(other, null, DEPOSIT, 2, null, "100");
        transaction(other, apple, BUY, 7, "1", "100");
        holdingService.recalculateHoldings(other.getId());

        List<TradeResponseDTO> trades = service.recentTrades(userId, LocalDate.of(2026, 1, 7));

        assertThat(trades).extracting(TradeResponseDTO::accountId, TradeResponseDTO::type,
                        TradeResponseDTO::percentBefore, TradeResponseDTO::percentAfter)
                .containsExactlyInAnyOrder(tuple(account.getId().toString(), "SELL", "19.9", "0.0"),
                        tuple(other.getId().toString(), "BUY", "0.0", "100.0"));
    }

    @Test
    void recentTrades_areNone_withoutTrades() {
        assertThat(service.recentTrades(UUID.randomUUID(), LocalDate.of(2026, 1, 1))).isEmpty();
    }

    private InvestmentAccount account(UUID owner) {
        InvestmentAccount created = new InvestmentAccount();
        created.setUserId(owner);
        created.setAccountType(AccountType.BROKERAGE);
        created.setBrokerName("XTB");
        created.setCurrency("PLN");
        return accountRepository.saveAndFlush(created);
    }

    private Instrument instrument(String name, String ticker) {
        Instrument instrument = new Instrument();
        instrument.setName(name);
        instrument.setInstrumentType(InstrumentType.STOCK);
        instrument.addListing(ticker, null, "PLN");
        return instrumentRepository.save(instrument);
    }

    private InvestmentTransaction transaction(InvestmentAccount on, Instrument instrument, TransactionType type, int day,
                                              String quantity, String amount) {
        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(on);
        transaction.setInstrument(instrument);
        transaction.setTransactionType(type);
        transaction.setTransactionDate(LocalDate.of(2026, 1, day));
        if (quantity != null) {
            transaction.setQuantity(new BigDecimal(quantity));
            transaction.setPrice(new BigDecimal(amount).divide(new BigDecimal(quantity)));
            transaction.setPriceCurrency("PLN");
        }
        transaction.setAmount(new BigDecimal(amount));
        transaction.setCurrency("PLN");
        return transactionRepository.save(transaction);
    }
}

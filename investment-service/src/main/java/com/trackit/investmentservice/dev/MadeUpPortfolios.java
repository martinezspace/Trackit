package com.trackit.investmentservice.dev;

import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.service.HoldingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.DEPOSIT;
import static com.trackit.investmentservice.model.TransactionType.DIVIDEND;
import static com.trackit.investmentservice.model.TransactionType.SELL;

/**
 * Portfolios for the made-up people of social-service's local profile (Ola, Adam and Kasia), so that what they share
 * and post can be seen. Only under the local profile, and only for someone without accounts yet. Trades are at the
 * closing price of their day from the prices already in the database, and a share without prices is left out.
 */
@Slf4j
@Component
@Profile("local")
@RequiredArgsConstructor
public class MadeUpPortfolios {

    static final UUID OLA = UUID.fromString("00000000-0000-0000-0000-000000000002");
    static final UUID ADAM = UUID.fromString("00000000-0000-0000-0000-000000000003");
    static final UUID KASIA = UUID.fromString("00000000-0000-0000-0000-000000000004");

    private final InvestmentAccountRepository accountRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final InstrumentRepository instrumentRepository;
    private final HoldingService holdingService;
    private final JdbcClient jdbcClient;

    //What happened on an account. For a trade, the amount is worked out from the price.
    private record Step(String date, TransactionType type, String ticker, String quantity, String amount) {
        static Step deposit(String date, String amount) {
            return new Step(date, DEPOSIT, null, null, amount);
        }

        static Step buy(String date, String ticker, String quantity) {
            return new Step(date, BUY, ticker, quantity, null);
        }

        static Step sell(String date, String ticker, String quantity) {
            return new Step(date, SELL, ticker, quantity, null);
        }

        static Step dividend(String date, String ticker, String amount) {
            return new Step(date, DIVIDEND, ticker, null, amount);
        }
    }

    private record Price(UUID instrumentId, BigDecimal close) {}

    @EventListener(ApplicationReadyEvent.class)
    public void addThem() {
        add(OLA, AccountType.IKE, "XTB", "IKE", "EUR", List.of(
                Step.deposit("2026-01-05", "40000"),
                Step.buy("2026-01-06", "SXR8.DE", "25"),
                Step.buy("2026-01-06", "SXRV.DE", "8"),
                Step.buy("2026-02-10", "ASML.NL", "3"),
                Step.buy("2026-03-16", "SAP.DE", "6"),
                Step.buy("2026-04-20", "MC.FR", "3"),
                Step.deposit("2026-06-02", "8000"),
                Step.buy("2026-06-03", "SXR8.DE", "6"),
                Step.sell("2026-12-10", "MC.FR", "3"),
                Step.buy("2026-12-18", "ASML.NL", "1")));
        add(ADAM, AccountType.BROKERAGE, "XTB", "US shares", "USD", List.of(
                Step.deposit("2026-01-05", "25000"),
                Step.buy("2026-01-07", "NVDA.US", "40"),
                Step.buy("2026-01-07", "AVGO.US", "15"),
                Step.buy("2026-02-12", "AAPL.US", "15"),
                Step.buy("2026-03-03", "NFLX.US", "30"),
                Step.buy("2026-05-14", "UBER.US", "30"),
                Step.buy("2026-09-09", "NOW.US", "3"),
                Step.sell("2026-12-12", "NFLX.US", "30"),
                Step.buy("2026-12-17", "NVDA.US", "10")));
        add(KASIA, AccountType.BROKERAGE, "Trading 212", "Dividends", "EUR", List.of(
                Step.deposit("2026-03-23", "15000"),
                Step.buy("2026-03-24", "MSF.DE", "10"),
                Step.buy("2026-03-24", "DHL.DE", "60"),
                Step.buy("2026-03-24", "SAN1.ES", "300"),
                Step.buy("2026-03-24", "SAP.DE", "10"),
                Step.dividend("2026-05-10", "DHL.DE", "110.40"),
                Step.deposit("2026-07-01", "3000"),
                Step.buy("2026-07-02", "DSY.FR", "40"),
                Step.sell("2026-12-15", "DHL.DE", "20"),
                Step.buy("2026-12-19", "SAN1.ES", "200")));
        add(KASIA, AccountType.IKE, "XTB", "Growth", "USD", List.of(
                Step.deposit("2026-04-01", "10000"),
                Step.buy("2026-04-02", "APP.US", "5"),
                Step.buy("2026-04-02", "NBIS.US", "30"),
                Step.buy("2026-12-16", "NBIS.US", "20")));
    }

    private void add(UUID userId, AccountType type, String broker, String name, String currency, List<Step> steps) {
        boolean has = accountRepository.findByUserId(userId).stream()
                .anyMatch(account -> name.equals(account.getDisplayName()));
        if (has) return;

        InvestmentAccount account = new InvestmentAccount();
        account.setUserId(userId);
        account.setAccountType(type);
        account.setBrokerName(broker);
        account.setDisplayName(name);
        account.setCurrency(currency);
        account = accountRepository.save(account);

        for (Step step : steps) {
            InvestmentTransaction transaction = new InvestmentTransaction();
            transaction.setAccount(account);
            transaction.setTransactionType(step.type());
            transaction.setTransactionDate(LocalDate.parse(step.date()));
            transaction.setCurrency(currency);
            if (step.ticker() != null) {
                Optional<Price> price = priceOf(step.ticker(), LocalDate.parse(step.date()));
                if (price.isEmpty()) {
                    log.info("Made-up portfolios: no price of {} on {}, left out", step.ticker(), step.date());
                    continue;
                }
                transaction.setInstrument(instrumentRepository.getReferenceById(price.get().instrumentId()));
                if (step.quantity() != null) {
                    BigDecimal quantity = new BigDecimal(step.quantity());
                    transaction.setQuantity(quantity);
                    transaction.setPrice(price.get().close());
                    transaction.setPriceCurrency(currency);
                    transaction.setAmount(quantity.multiply(price.get().close()).setScale(2, RoundingMode.HALF_UP));
                }
            }
            if (step.amount() != null) transaction.setAmount(new BigDecimal(step.amount()));
            transactionRepository.save(transaction);
        }
        holdingService.recalculateHoldings(account.getId());
        log.info("Made-up portfolios: added {} for {}", name, userId);
    }

    //The newest closing price on or before the day, of the primary listing
    private Optional<Price> priceOf(String ticker, LocalDate date) {
        return jdbcClient.sql("""
                        SELECT l.instrument_id, p.close_price FROM listings l
                        JOIN prices p ON p.listing_id = l.id
                        WHERE l.is_primary AND l.ticker = :ticker AND p.price_date <= :date
                        ORDER BY p.price_date DESC LIMIT 1
                        """)
                .param("ticker", ticker)
                .param("date", date)
                .query((row, i) -> new Price(row.getObject(1, UUID.class), row.getBigDecimal(2)))
                .optional();
    }
}

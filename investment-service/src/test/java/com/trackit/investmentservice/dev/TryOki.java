package com.trackit.investmentservice.dev;

import com.trackit.investmentservice.InvestmentServiceApplication;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.PriceHistory;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import com.trackit.investmentservice.service.HoldingService;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Not a test: starts investment-service on 8080 with two made-up OKIs, as if it was 15 March 2027, so that the OKI tax
 * can be seen before there is any. The database is its own, in memory, and gone when this stops. Commands: Claude guide.
 *
 * Prices never move, so the numbers can be checked by hand: on average 90,000 zł that can be tax-free and 70,000 zł
 * taxed, of which 30,000 zł is the fund TrackIt asks about. 0.85% of 70,000 is 595.00, and once the fund is
 * tax-free, 0.85% of 40,000 and of the 20,000 above the limit is 510.00.
 */
public class TryOki {

    private static final LocalDate TODAY = LocalDate.of(2027, 3, 15);

    //"You" on the dev server without a login (web/src/lib/devUser.ts)
    private static final UUID YOU = UUID.fromString("00000000-0000-0000-0000-000000000001");

    public static void main(String[] args) {
        //Named here, so that nothing in the terminal's environment can point it at a real database or login
        SpringApplication.from(InvestmentServiceApplication::main).with(MadeUp.class).run(
                "--spring.datasource.url=jdbc:tc:postgresql:16-alpine:///tryoki?TC_TMPFS=/var/lib/postgresql/data:rw",
                "--spring.datasource.username=test", "--spring.datasource.password=test",
                "--login.issuer=", "--login.client-id=", "--login.test-users=true",
                //The tests' settings are here too, and those never call the real one
                "--bonds.data-url=https://api.dane.gov.pl/1.4", "--property.address-url=https://services.gugik.gov.pl/uug/",
                "--property.register-url=https://mapy.geoportal.gov.pl/wss/service/rcn", "--server.port=8080");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class MadeUp {

        @Bean
        @Primary
        Clock inMarch() {
            Clock now = Clock.system(ZoneId.of("Europe/Warsaw"));
            Duration ahead = Duration.ofDays(TODAY.toEpochDay() - LocalDate.now(now).toEpochDay());
            return Clock.offset(now, ahead);
        }

        @Bean
        ApplicationListener<ApplicationReadyEvent> addAccounts(
                InvestmentAccountRepository accounts, InstrumentRepository instruments,
                InvestmentTransactionRepository transactions, PriceHistoryRepository prices, HoldingService holdings) {
            return ready -> {
                LocalDate january = LocalDate.of(2027, 1, 4);
                InvestmentAccount xtb = accounts.save(account("XTB", "XTB OKI"));
                transactions.save(transaction(xtb, TransactionType.DEPOSIT, january, "150000"));
                buy(xtb, january, "100", "500", instruments.save(
                        instrument("Example Polish share", "EXPL", "PL0000000001", InstrumentType.STOCK)), transactions, prices);
                buy(xtb, january, "100", "400", instruments.save(
                        instrument("Example American share", "EXUS", "US0000000001", InstrumentType.STOCK)), transactions, prices);
                buy(xtb, january, "100", "300", instruments.save(
                        instrument("Example fund of Polish shares", "EXFD", "PL0000000002", InstrumentType.ETF)), transactions, prices);
                holdings.recalculateHoldings(xtb.getId());

                InvestmentAccount mbank = accounts.save(account("mBank", "mBank OKI"));
                transactions.save(transaction(mbank, TransactionType.DEPOSIT, LocalDate.of(2027, 2, 1), "10000"));
            };
        }

        private static void buy(InvestmentAccount account, LocalDate date, String quantity, String price,
                                Instrument instrument, InvestmentTransactionRepository transactions,
                                PriceHistoryRepository prices) {
            PriceHistory close = new PriceHistory();
            close.setListing(instrument.getPrimaryListing());
            close.setPriceDate(date);
            close.setClosePrice(new BigDecimal(price));
            close.setCurrency("PLN");
            prices.save(close);

            InvestmentTransaction trade = transaction(account, TransactionType.BUY, date,
                    new BigDecimal(quantity).multiply(new BigDecimal(price)).toPlainString());
            trade.setInstrument(instrument);
            trade.setQuantity(new BigDecimal(quantity));
            trade.setPrice(new BigDecimal(price));
            trade.setPriceCurrency("PLN");
            transactions.save(trade);
        }

        private static InvestmentAccount account(String broker, String name) {
            InvestmentAccount account = new InvestmentAccount();
            account.setUserId(YOU);
            account.setAccountType(AccountType.OKI);
            account.setBrokerName(broker);
            account.setDisplayName(name);
            account.setCurrency("PLN");
            return account;
        }

        private static Instrument instrument(String name, String ticker, String isin, InstrumentType type) {
            Instrument instrument = new Instrument();
            instrument.setName(name);
            instrument.setIsin(isin);
            instrument.setInstrumentType(type);
            instrument.setCountry(isin.substring(0, 2));
            instrument.setConfirmed(true);
            instrument.addListing(ticker, null, "PLN");
            return instrument;
        }

        private static InvestmentTransaction transaction(InvestmentAccount account, TransactionType type,
                                                         LocalDate date, String amount) {
            InvestmentTransaction transaction = new InvestmentTransaction();
            transaction.setAccount(account);
            transaction.setTransactionType(type);
            transaction.setTransactionDate(date);
            transaction.setAmount(new BigDecimal(amount));
            transaction.setCurrency("PLN");
            return transaction;
        }
    }
}

package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.IssueKind;
import com.trackit.investmentservice.model.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class Trading212StandardParserTest {

    private Trading212StandardParser parser;

    private static final String CSV_HEADER =
            "Action,Time,ISIN,Ticker,Name,Notes,ID,No. of shares,Price / share," +
                    "Currency (Price / share),Exchange rate,Result,Currency (Result)," +
                    "Total,Currency (Total),Currency conversion from amount," +
                    "Currency (Currency conversion from amount),Currency conversion to amount," +
                    "Currency (Currency conversion to amount),Currency conversion fee," +
                    "Currency (Currency conversion fee)\n";

    @BeforeEach
    void setUp() {
        parser = new Trading212StandardParser();
    }

    private InputStream toStream(String csv) {
        return new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8));
    }

    // BUY transactions
    @Test
    void parse_returnsMarketBuyTransaction() {
        String csv = CSV_HEADER +
                "Market buy,2024-01-30 08:00:32,IE00B5BMR087,SXR8,iShares Core S&P 500,," +
                "EOF123,1.15,516.75,PLN,1.0,,,600.00,PLN,,,,,3.59,PLN\n";

        List<ParsedTransaction> result = parser.parse(toStream(csv)).getTransactions();

        assertThat(result).hasSize(1);
        ParsedTransaction t = result.get(0);
        assertThat(t.getTransactionType()).isEqualTo(TransactionType.BUY);
        assertThat(t.getIsin()).isEqualTo("IE00B5BMR087");
        assertThat(t.getTicker()).isEqualTo("SXR8");
        assertThat(t.getExternalId()).isEqualTo("EOF123");
        assertThat(t.getQuantity()).isEqualByComparingTo(new BigDecimal("1.15"));
        assertThat(t.getPrice()).isEqualByComparingTo(new BigDecimal("516.75"));
        assertThat(t.getCurrency()).isEqualTo("PLN");
    }

    @Test
    void parse_returnsLimitBuyTransaction() {
        String csv = CSV_HEADER +
                "Limit buy,2024-02-01 10:00:00,IE00B5BMR087,SXR8,iShares Core S&P 500,," +
                "EOF456,2.00,500.00,USD,1.0,,,1000.00,PLN,,,,,0.00,PLN\n";

        List<ParsedTransaction> result = parser.parse(toStream(csv)).getTransactions();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTransactionType()).isEqualTo(TransactionType.BUY);
    }

    // SELL transactions
    @Test
    void parse_returnsMarketSellTransaction() {
        String csv = CSV_HEADER +
                "Market sell,2024-03-15 14:30:00,IE00B5BMR087,SXR8,iShares Core S&P 500,," +
                "EOF789,1.15,550.00,USD,1.0,,,-632.50,PLN,,,,,0.00,PLN\n";

        List<ParsedTransaction> result = parser.parse(toStream(csv)).getTransactions();

        assertThat(result).hasSize(1);
        ParsedTransaction t = result.get(0);
        assertThat(t.getTransactionType()).isEqualTo(TransactionType.SELL);
        assertThat(t.getAmount()).isEqualByComparingTo(new BigDecimal("632.50")); // abs value
    }

    // DIVIDEND transactions
    @Test
    void parse_returnsDividendTransaction() {
        String csv = CSV_HEADER +
                "Dividend (Ordinary),2024-04-01 09:00:00,IE00B5BMR087,SXR8,iShares Core S&P 500,," +
                "EOF999,0.00,0.00,USD,1.0,,,12.50,PLN,,,,,0.00,PLN\n";

        List<ParsedTransaction> result = parser.parse(toStream(csv)).getTransactions();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTransactionType()).isEqualTo(TransactionType.DIVIDEND);
    }

    // Skipped rows
    @Test
    void parse_returnsDeposit_withoutInstrument() {
        String csv = CSV_HEADER +
                "Deposit,2024-01-01 10:00:00,,,,,DEP001,,,,,,,3000.00,PLN,,,,,\n";

        ParsedTransaction t = parser.parse(toStream(csv)).getTransactions().get(0);

        assertThat(t.getTransactionType()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(t.getAmount()).isEqualByComparingTo("3000");
        assertThat(t.getCurrency()).isEqualTo("PLN");
        assertThat(t.getInstrumentName()).isNull();
        assertThat(t.getQuantity()).isNull();
    }

    @Test
    void parse_returnsInterestOnCash() {
        String csv = CSV_HEADER +
                "Interest on cash,2024-01-02 02:00:00,,,,,INT001,,,,,,,0.43,PLN,,,,,\n";

        ParsedTransaction t = parser.parse(toStream(csv)).getTransactions().get(0);

        assertThat(t.getTransactionType()).isEqualTo(TransactionType.INTEREST);
        assertThat(t.getAmount()).isEqualByComparingTo("0.43");
    }

    @Test
    void parse_reportsTradeWithNoIsin() {
        String csv = CSV_HEADER +
                "Market buy,2024-01-30 08:00:32,,SXR8,iShares Core S&P 500,," +
                "EOF123,1.15,516.75,USD,1.0,,,600.00,PLN,,,,,3.59,PLN\n";

        ParsedFile file = parser.parse(toStream(csv));

        assertThat(file.getTransactions()).isEmpty();
        assertThat(file.getIssues()).containsExactly(
                new ParsedFile.RowIssue(2, IssueKind.FAILED, "The trade has no ISIN"));
    }

    // Multiple rows
    @Test
    void parse_returnsMultipleTransactions() {
        String csv = CSV_HEADER +
                "Market buy,2024-01-30 08:00:32,IE00B5BMR087,SXR8,iShares Core S&P 500,," +
                "EOF001,1.15,516.75,USD,1.0,,,600.00,PLN,,,,,0.00,PLN\n" +
                "Interest on cash,2024-01-31 02:00:00,,,,,INT001,,,,,,,0.43,PLN,,,,,\n" +
                "Market buy,2024-02-01 09:00:00,IE00B53SZB19,SXRV,iShares NASDAQ 100,," +
                "EOF002,0.50,900.00,EUR,1.0,,,450.00,PLN,,,,,0.00,PLN\n";

        List<ParsedTransaction> result = parser.parse(toStream(csv)).getTransactions();

        assertThat(result).extracting(ParsedTransaction::getIsin)
                .containsExactly("IE00B5BMR087", null, "IE00B53SZB19");
    }

    // Empty file
    @Test
    void parse_returnsEmptyList_whenOnlyHeader() {
        List<ParsedTransaction> result = parser.parse(toStream(CSV_HEADER)).getTransactions();
        assertThat(result).isEmpty();
    }

    // Amount fallback — quantity x price when total missing
    @Test
    void parse_calculatesAmountFromQuantityAndPrice_whenTotalMissing() {
        // Only 13 columns — no Total column
        String csv = "Action,Time,ISIN,Ticker,Name,Notes,ID,No. of shares,Price / share," +
                "Currency (Price / share),Exchange rate,Result,Currency (Result)\n" +
                "Market buy,2024-01-30 08:00:32,IE00B5BMR087,SXR8,iShares Core S&P 500,," +
                "EOF123,2.00,500.00,USD,1.0,,\n";

        List<ParsedTransaction> result = parser.parse(toStream(csv)).getTransactions();

        assertThat(result).hasSize(1);
        // amount = 2.00 * 500.00 = 1000.00
        assertThat(result.get(0).getAmount()).isEqualByComparingTo(new BigDecimal("1000.00"));
        assertThat(result.get(0).getCurrency()).isEqualTo("USD");
    }

    // Currencies

    @Test
    void parse_keepsPriceAndTotalCurrencyApart() {
        //The ticker AMD is three capital letters, like a currency
        String csv = CSV_HEADER +
                "Market buy,2024-01-30 08:00:32,US0079031078,AMD,Advanced Micro Devices,," +
                "EOF1,2,170.00,USD,1.08,,,315.28,EUR,,,,,0.47,EUR\n";

        ParsedTransaction t = parser.parse(toStream(csv)).getTransactions().get(0);

        assertThat(t.getPriceCurrency()).isEqualTo("USD");
        assertThat(t.getAmount()).isEqualByComparingTo("315.28");
        assertThat(t.getCurrency()).isEqualTo("EUR");
        assertThat(t.getFee()).isEqualByComparingTo("0.47");
    }

    @Test
    void parse_convertsPenceToPounds() {
        String csv = CSV_HEADER +
                "Market buy,2024-01-30 08:00:32,GB0002374006,DGE,Diageo,," +
                "EOF1,10,2850.50,GBX,0.0117,,,333.50,EUR,,,,,,\n";

        ParsedTransaction t = parser.parse(toStream(csv)).getTransactions().get(0);

        assertThat(t.getPrice()).isEqualByComparingTo("28.505");
        assertThat(t.getPriceCurrency()).isEqualTo("GBP");
    }

    @Test
    void parse_findsColumnsByName_whenOrderAndVersionDiffer() {
        String csv = "\ufeffTime,Action,Total (EUR),Name,ISIN,Ticker,ID,Currency (Price / share),Price / share,No. of shares\n" +
                "2024-01-30 08:00:32.123,Limit sell,-200.00,\"Apple, Inc.\",US0378331005,AAPL,EOF1,USD,108.00,2\n";

        ParsedTransaction t = parser.parse(toStream(csv)).getTransactions().get(0);

        assertThat(t.getTransactionType()).isEqualTo(TransactionType.SELL);
        assertThat(t.getInstrumentName()).isEqualTo("Apple, Inc.");
        assertThat(t.getAmount()).isEqualByComparingTo("200");
        assertThat(t.getCurrency()).isEqualTo("EUR");
        assertThat(t.getPriceCurrency()).isEqualTo("USD");
    }

    // Order types and other rows

    @Test
    void parse_returnsStopOrders() {
        String csv = CSV_HEADER +
                "Stop buy,2024-01-30 08:00:32,IE00B5BMR087,SXR8,iShares,,E1,1,500.00,EUR,1,,,500.00,EUR,,,,,,\n" +
                "Stop limit sell,2024-01-31 08:00:32,IE00B5BMR087,SXR8,iShares,,E2,1,510.00,EUR,1,,,510.00,EUR,,,,,,\n";

        assertThat(parser.parse(toStream(csv)).getTransactions())
                .extracting(ParsedTransaction::getTransactionType)
                .containsExactly(TransactionType.BUY, TransactionType.SELL);
    }

    @Test
    void parse_reportsUnsupportedRowsAndBrokenNumbers() {
        String csv = CSV_HEADER +
                "Currency conversion,2024-01-30 08:00:32,,,,,C1,,,,,,,10.00,EUR,,,,,,\n" +
                "Card debit,2024-01-30 08:00:32,,,,,K1,,,,,,,10.00,EUR,,,,,,\n" +
                "Market buy,2024-01-30 08:00:32,IE00B5BMR087,SXR8,iShares,,E1,abc,500.00,EUR,1,,,500.00,EUR,,,,,,\n";

        assertThat(parser.parse(toStream(csv)).getIssues()).containsExactly(
                new ParsedFile.RowIssue(2, IssueKind.FAILED, "The currency conversion doesn't say what was exchanged"),
                new ParsedFile.RowIssue(3, IssueKind.UNKNOWN, "'Card debit' is a kind of row TrackIt doesn't know"),
                new ParsedFile.RowIssue(4, IssueKind.FAILED, "'No. of shares' isn't a number"));
    }

    @Test
    void parse_buildsDifferentStableIds_whenIdIsEmpty() {
        String csv = CSV_HEADER +
                "Dividend (Ordinary),2024-04-01 09:00:00,US0378331005,AAPL,Apple,,,2,0.24,USD,,,,0.40,EUR,,,,,,\n" +
                "Dividend (Ordinary),2024-04-01 09:00:00,US5949181045,MSFT,Microsoft,,,1,0.75,USD,,,,0.60,EUR,,,,,,\n";

        List<String> first = parser.parse(toStream(csv)).getTransactions().stream()
                .map(ParsedTransaction::getExternalId).toList();
        List<String> second = parser.parse(toStream(csv)).getTransactions().stream()
                .map(ParsedTransaction::getExternalId).toList();

        assertThat(first).doesNotHaveDuplicates().doesNotContain("").isEqualTo(second);
    }

    @Test
    void parse_throwsFileFormatException_whenNotATrading212File() {
        assertThatThrownBy(() -> parser.parse(toStream("Data,Kwota\n2024-01-01,10\n")))
                .isInstanceOf(FileFormatException.class)
                .hasMessageContaining("Trading 212");
    }

    //Exports since 2026 name the time zone in the header and in every value
    @Test
    void parse_readsUtcColumn_inPolishTime() {
        String csv = CSV_HEADER.replace(",Time,", ",Time (UTC),") +
                "Deposit,2025-12-31 23:30:00+00:00,,,,,D1,,,,,,,10.00,EUR,,,,,,\n" +
                "Deposit,2026-07-01 12:00:00.123+00:00,,,,,D2,,,,,,,10.00,EUR,,,,,,\n";

        ParsedFile file = parser.parse(toStream(csv));

        assertThat(file.getIssues()).isEmpty();
        assertThat(file.getTransactions().get(0).getTransactionDate()).isEqualTo("2026-01-01");
        assertThat(file.getTransactions().get(0).getTransactionTime()).isEqualTo("00:30:00");
        assertThat(file.getTransactions().get(1).getTransactionTime()).isEqualTo("14:00:00.123");
    }

    @Test
    void parse_readsSharesMovedToAnotherBroker() {
        String csv = CSV_HEADER +
                "Transfer out,2026-03-02 12:00:00,IE00B5BMR087,SXR8,iShares Core S&P 500,,T1,5,500.00,EUR,1.0,0.00,PLN,10650.00,PLN,,,,,,\n";

        assertThat(parser.parse(toStream(csv)).getTransactions()).singleElement().satisfies(moved -> {
            assertThat(moved.getTransactionType()).isEqualTo(TransactionType.TRANSFER_OUT);
            assertThat(moved.getIsin()).isEqualTo("IE00B5BMR087");
            assertThat(moved.getQuantity()).isEqualByComparingTo("5");
            //What was once paid for them
            assertThat(moved.getAmount()).isEqualByComparingTo("10650.00");
            assertThat(moved.getCurrency()).isEqualTo("PLN");
        });
    }

    @Test
    void parse_explainsSharesMovedFromAnotherBroker() {
        String csv = CSV_HEADER +
                "Transfer in,2026-03-02 12:00:00,IE00B5BMR087,SXR8,iShares Core S&P 500,,T1,5,500.00,EUR,1.0,0.00,PLN,10650.00,PLN,,,,,,\n";

        assertThat(parser.parse(toStream(csv)).getIssues()).containsExactly(new ParsedFile.RowIssue(
                2, IssueKind.SKIPPED, "Moving shares from another broker isn't supported yet"));
    }

    @Test
    void parse_readsBothSidesOfACurrencyConversion_withTheFeeTakenOff() {
        String csv = CSV_HEADER +
                "Currency conversion,2024-01-31 12:33:30,,,,1000.00 PLN -> 230.00 EUR,C1,,,,,,,-1.00,EUR,1000.00,PLN,230.00,EUR,-1.00,EUR\n" +
                "Currency conversion,2024-01-31 16:28:52,,,,100.00 PLN -> 23.00 EUR,C2,,,,,,,-2.00,PLN,100.00,PLN,23.00,EUR,-2.00,PLN\n";

        ParsedFile file = parser.parse(toStream(csv));

        assertThat(file.getIssues()).isEmpty();
        assertThat(file.getTransactions()).extracting(ParsedTransaction::getExternalId,
                        ParsedTransaction::getTransactionType, parsed -> parsed.getAmount().toPlainString(),
                        ParsedTransaction::getCurrency)
                .containsExactly(
                        tuple("C1", TransactionType.CONVERSION_OUT, "1000.00", "PLN"),
                        tuple("C1-to", TransactionType.CONVERSION_IN, "229.00", "EUR"),
                        tuple("C2", TransactionType.CONVERSION_OUT, "102.00", "PLN"),
                        tuple("C2-to", TransactionType.CONVERSION_IN, "23.00", "EUR"));
    }
}

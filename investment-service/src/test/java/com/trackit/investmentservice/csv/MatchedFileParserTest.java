package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.IssueKind;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.tables.ColumnMatch;
import com.trackit.tables.MatchedFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

//Everything here is guessed from the names of the columns, unless a test says otherwise
class MatchedFileParserTest {

    private final MatchedFileParser parser = new MatchedFileParser();
    private final InvestmentAccount account = new InvestmentAccount();

    MatchedFileParserTest() {
        account.setAccountType(AccountType.BROKERAGE);
        account.setCurrency("PLN");
    }

    @Test
    void parse_readsAPolishFile() {
        ParsedFile file = parse("""
                Data transakcji;Rodzaj operacji;Walor;Liczba;Cena;Kwota;Prowizja;Waluta
                05.01.2026 09:15;Wpłata;;;;10 000,00;;PLN
                07.01.2026 10:30;Kupno;CDPROJEKT;10;250,00;2 509,75;9,75;PLN
                08.01.2026;Sprzedaż;CDPROJEKT;4;260,00;1 040,00;5,00;PLN
                09.01.2026;Dywidenda;CDPROJEKT;;;12,50;;PLN
                10.01.2026;Podatek od dywidendy;CDPROJEKT;;;-2,38;;PLN
                Razem;;;;;99 999,00;;
                """);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, each -> each.getTransactionDate().toString(),
                        each -> each.getAmount().toPlainString(), ParsedTransaction::getIsin)
                .containsExactly(
                        tuple(TransactionType.DEPOSIT, "2026-01-05", "10000.00", null),
                        //The amount has the commission in it already, and the sale's doesn't
                        tuple(TransactionType.BUY, "2026-01-07", "2509.75", "PLOPTTC00011"),
                        tuple(TransactionType.SELL, "2026-01-08", "1035.00", "PLOPTTC00011"),
                        tuple(TransactionType.DIVIDEND, "2026-01-09", "12.50", "PLOPTTC00011"),
                        tuple(TransactionType.TAX, "2026-01-10", "2.38", "PLOPTTC00011"));
        assertThat(file.getTransactions().get(1).getTransactionTime()).isEqualTo(LocalTime.of(10, 30));
        assertThat(file.getTransactions().get(2).getTransactionTime()).isNull();
        assertThat(file.getTransactions().get(1).getPriceCurrency()).isEqualTo("PLN");
        assertThat(file.getIssues()).hasSize(1);
        assertThat(file.getIssues().getFirst().reason()).isEqualTo("The date in this row can't be read");
    }

    @Test
    void parse_tellsSalesByTheirSign_whenNoColumnSaysWhatARowIs() {
        ParsedFile file = parse("""
                Date,Symbol,Quantity,Price,Currency
                2026-01-07,ABC.US,10,5.00,USD
                2026-01-08,ABC.US,-4,6.00,USD
                """);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, each -> each.getQuantity().toPlainString(),
                        each -> each.getAmount().toPlainString(), ParsedTransaction::getCurrency)
                .containsExactly(tuple(TransactionType.BUY, "10", "50.00", "USD"), tuple(TransactionType.SELL, "4", "24.00", "USD"));
    }

    @Test
    void parse_tellsSalesByTheMoney_whenOnlyAmountsHaveAMinus() {
        ParsedFile file = parse("""
                Date,Symbol,Quantity,Amount
                2026-01-07,ABC,10,-50.00
                2026-01-08,ABC,4,24.00
                2026-01-09,,,100.00
                2026-01-10,,,-30.00
                """);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType)
                .containsExactly(TransactionType.BUY, TransactionType.SELL, TransactionType.DEPOSIT, TransactionType.WITHDRAWAL);
        assertThat(file.getTransactions().getFirst().getPrice()).isEqualByComparingTo("5");
    }

    @Test
    void parse_keepsThePriceInItsOwnCurrency_andTurnsPenceIntoPounds() {
        ParsedFile file = parse("""
                Date,Type,ISIN,Quantity,Price,Price currency,Total,Currency
                2026-01-07,Buy,US0378331005,2,200.00,USD,1450.00,PLN
                2026-01-08,Buy,GB0002374006,2,2500,GBX,240.00,PLN
                """);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getPriceCurrency, each -> each.getPrice().stripTrailingZeros().toPlainString())
                .containsExactly(tuple("USD", "200"), tuple("GBP", "25"));
        assertThat(file.getIssues()).isEmpty();
    }

    @Test
    void parse_leavesThePriceWithoutACurrency_whenItClearlyIsntTheAccounts() {
        ParsedFile file = parse("Date,Type,Symbol,Quantity,Price,Total\n2026-01-07,Buy,AAPL,2,200.00,1450.00\n");

        assertThat(file.getTransactions().getFirst().getPriceCurrency()).isNull();
        assertThat(file.getTransactions().getFirst().getAmount()).isEqualByComparingTo("1450");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2026-01-07,Buy,ABC,,5.00,50.00,USD,USD    | FAILED  | The trade has no quantity",
            "2026-01-07,Buy,,10,5.00,50.00,USD,USD     | FAILED  | The trade doesn't say which share it's of",
            "2026-01-07,Buy,ABC,10,5.00,500.00,USD,USD | FAILED  | The quantity and price don't give the amount",
            "2026-01-07,Buy,ABC,10,5.00,,USD,EUR       | FAILED  | The trade has no amount",
            "2026-01-07,Buy,ABC,10,,,USD,EUR           | FAILED  | The trade has no price",
            "2026-01-07,Buy,ABC,ten thousand,5,5,,     | FAILED  | A number in this row can't be read",
            "2026-01-07,Deposit,,,,,USD,               | FAILED  | The row has no amount",
            "2026-01-07,,ABC,10,5.00,50.00,USD,USD     | FAILED  | The row doesn't say what kind it is",
            "2026-01-07,Bonus,,,,5.00,USD,             | UNKNOWN | This is a kind of row TrackIt doesn't know",
            "2026-01-07,Dividend,ABC,,,-5.00,USD,      | SKIPPED | Corrections aren't supported yet",
            "2026-01-07,Deposit,,,,0.00,USD,           | SKIPPED | No money moved in this row",
            ",Buy,ABC,10,5.00,50.00,USD,USD            | SKIPPED | The row has no date"})
    void parse_saysWhyARowIsntImported(String row, IssueKind kind, String reason) {
        ParsedFile file = parse("Date,Type,Symbol,Quantity,Price,Amount,Currency,Price currency\n" + row + "\n"
                + "2026-01-01,Buy,ABC,10,5.00,50.00,USD,USD\n");

        assertThat(file.getTransactions()).hasSize(1);
        assertThat(file.getIssues()).containsExactly(new ParsedFile.RowIssue(2, kind, reason));
    }

    @Test
    void parse_neverTakesSomethingElseForAnIsin() {
        ParsedFile file = parse("""
                Date,Type,ISIN,Name,Quantity,Price
                2026-01-07,Buy,US0378331005,Apple,1,5.00
                2026-01-07,Buy,US0378331006,Made up,1,5.00
                2026-01-07,Buy,US0378331006,,1,5.00
                """);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getIsin).containsExactly("US0378331005", null);
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::reason).containsExactly("The ISIN isn't one");
    }

    @Test
    void parse_takesFundsOfAPpkForFunds_andEtfsForEtfs() {
        String rows = "Date,Type,Name,Quantity,Price\n2026-01-07,Buy,iShares Core S&P 500 UCITS ETF,1,5.00\n2026-01-07,Buy,Netflix,1,5.00\n";
        assertThat(parse(rows).getTransactions()).extracting(ParsedTransaction::getInstrumentType)
                .containsExactly(InstrumentType.ETF, InstrumentType.STOCK);

        account.setAccountType(AccountType.PPK);
        assertThat(parse(rows).getTransactions()).extracting(ParsedTransaction::getInstrumentType).containsOnly(InstrumentType.FUND);
    }

    @Test
    void parse_givesARowTheSameId_whateverItsFeeColumnIs() {
        String rows = "Date,Type,Symbol,Quantity,Price,Fee\n2026-01-07,Buy,ABC,1,5.00,1.00\n2026-01-07,Buy,ABC,1,5.00,1.00\n";
        List<String> withFee = parse(rows).getTransactions().stream().map(ParsedTransaction::getExternalId).toList();
        List<String> without = parse(rows, new ColumnMatch(0, 1, Map.of(0, "DATE", 1, "KIND", 2, "TICKER", 3, "QUANTITY", 4, "PRICE"),
                null, null, null)).getTransactions().stream().map(ParsedTransaction::getExternalId).toList();

        //Two alike in one file are two trades
        assertThat(withFee).doesNotHaveDuplicates().isEqualTo(without);
    }

    @Test
    void parse_doesWhatTheUserSaidAWordMeans() {
        ParsedFile file = parse("Date,Type,Amount\n2026-01-07,Bonus,5.00\n2026-01-08,Buy,5.00\n",
                new ColumnMatch(0, 1, Map.of(0, "DATE", 1, "KIND", 2, "AMOUNT"), Map.of("Bonus", "DEPOSIT", "Buy", "SKIP"), null, null));

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType).containsExactly(TransactionType.DEPOSIT);
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::kind).containsExactly(IssueKind.SKIPPED);
    }

    @Test
    void missing_namesWhatCantBeDoneWithout() {
        assertThat(BrokerFields.missing(match("Something,Else\na,b\n", ColumnMatch.NOTHING))).containsExactly("DATE", "KIND", "AMOUNT");
        assertThat(BrokerFields.missing(match("Date,Quantity,Price\n2026-01-01,1,2\n", ColumnMatch.NOTHING))).isEmpty();
    }

    @Test
    void everyMeaning_isAKindOfRow() {
        assertThat(BrokerFields.RULES.meanings()).extracting(meaning -> BrokerFields.Kind.valueOf(meaning.name()))
                .containsExactlyInAnyOrder(BrokerFields.Kind.values());
    }

    private ParsedFile parse(String text) {
        return parse(text, ColumnMatch.NOTHING);
    }

    private ParsedFile parse(String text, ColumnMatch asked) {
        MatchedFile file = match(text, asked);
        assertThat(BrokerFields.missing(file)).isEmpty();
        return parser.parse(file, account);
    }

    private static MatchedFile match(String text, ColumnMatch asked) {
        return MatchedFile.of(text.getBytes(StandardCharsets.UTF_8), asked, BrokerFields.RULES, fingerprint -> Optional.empty());
    }
}

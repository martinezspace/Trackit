package com.trackit.bankaccountservice.statement;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static com.trackit.bankaccountservice.statement.OtherStatements.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

//Every value is made up. The layouts are those of the banks' files.
class OtherBanksParserTest {

    private final List<StatementParser> parsers = List.of(new ErsteCsvParser(), new MbankCsvParser(), new PkoCsvParser(),
            new IngCsvParser(), new RevolutCsvParser());

    @Test
    void recognises_isTrueForExactlyOneParser() {
        assertThat(Stream.of(ErsteStatements.THREE_ROWS, MBANK_LIST, MBANK_STATEMENT, PKO, ING, REVOLUT)
                .map(file -> parsers.stream().filter(parser -> parser.recognises(file)).map(parser -> parser.format().bank()).toList()))
                .containsExactly(List.of("Erste"), List.of("mBank"), List.of("mBank"), List.of("PKO"), List.of("ING"), List.of("Revolut"));
        assertThat(parsers).noneMatch(parser -> parser.recognises("hello,world\n") || parser.recognises(""));
    }

    @Test
    void decode_readsBothEncodings() {
        assertThat(StatementText.decode("Żółw".getBytes(Charset.forName("windows-1250")))).isEqualTo("Żółw");
        assertThat(StatementText.decode("\uFEFFŻółw".getBytes(StandardCharsets.UTF_8))).isEqualTo("Żółw");
    }

    @Test
    void mbankList_givesEachAccountItsRows_andFindsTheirNumbers() {
        List<ParsedStatement> statements = new MbankCsvParser().parse(MBANK_LIST);

        assertThat(statements).extracting(ParsedStatement::iban, ParsedStatement::owner, ParsedStatement::currency)
                .containsExactly(tuple("PL11114020040000300201355387", "JAN TESTOWY", "PLN"),
                        tuple("PL22114020040000300201359999", "JAN TESTOWY", "EUR"));
        ParsedStatement first = statements.getFirst();
        assertThat(first.pending()).isEqualTo(1);
        assertThat(first.rows()).extracting(StatementRow::bookedOn, StatementRow::amount, StatementRow::counterparty,
                        StatementRow::counterpartyAccount, StatementRow::balanceAfter)
                .containsExactly(
                        tuple(LocalDate.of(2026, 11, 28), new BigDecimal("6543.21"), "FIRMA TESTOWA SP. Z O.O.", "PL33109010140000071219812874", null),
                        tuple(LocalDate.of(2026, 11, 30), new BigDecimal("50.00"), "ANNA NOWAK", null, null),
                        tuple(LocalDate.of(2026, 12, 1), new BigDecimal("-1022.15"), "SKLEP TESTOWY 12", null, null));
        assertThat(statements.getLast().rows()).extracting(StatementRow::amount).containsExactly(new BigDecimal("-3.00"));
    }

    @Test
    void mbankStatement_hasBalances_andLeavesOutTheClosingLine() {
        ParsedStatement statement = new MbankCsvParser().parse(MBANK_STATEMENT).getFirst();

        assertThat(statement.iban()).isEqualTo("PL11114020040000300201355387");
        assertThat(statement.failed()).isEmpty();
        assertThat(statement.rows()).extracting(StatementRow::amount, StatementRow::balanceAfter, StatementRow::counterparty)
                .containsExactly(tuple(new BigDecimal("1000.00"), new BigDecimal("1200.00"), "JAN NOWAK"),
                        tuple(new BigDecimal("-12.50"), new BigDecimal("1187.50"), null));
        assertThat(statement.rows().getFirst().counterpartyAccount()).isEqualTo("PL33109010140000071219812874");
    }

    @Test
    void pko_readsTheCellsWithoutAHeader_whateverTheirOrder() {
        ParsedStatement statement = new PkoCsvParser().parse(PKO).getFirst();

        assertThat(statement.iban()).isNull();
        assertThat(statement.label()).isNull();
        assertThat(statement.pending()).isEqualTo(1);
        assertThat(statement.failed()).isEmpty();
        assertThat(statement.rows()).extracting(StatementRow::amount, StatementRow::balanceAfter, StatementRow::counterparty,
                        StatementRow::counterpartyAccount, StatementRow::description)
                .containsExactly(
                        tuple(new BigDecimal("1500.00"), new BigDecimal("1954.40"), "ANNA NOWAK", "PL33109010140000071219812874", "Przelew na konto CZYNSZ"),
                        tuple(new BigDecimal("-45.60"), new BigDecimal("1908.80"), "SKLEP TESTOWY 12", null, "Płatność kartą 000123 74230"),
                        tuple(new BigDecimal("-2.00"), new BigDecimal("1906.80"), null, null, "Opłata za kartę"));
        assertThat(BalanceCheck.mismatched(statement.rows())).hasValueSatisfying(rows -> assertThat(rows).isEmpty());
    }

    @Test
    void ing_findsEachRowsAccount_andLeavesOutWhatIsOnlyHeld() {
        List<ParsedStatement> statements = new IngCsvParser().parse(ING);

        assertThat(statements).extracting(ParsedStatement::iban).containsExactly("PL11105000997603123456789123", "PL22105000997603123456780000");
        ParsedStatement first = statements.getFirst();
        assertThat(first.pending()).isEqualTo(1);
        assertThat(first.rows()).extracting(StatementRow::madeOn, StatementRow::bookedOn, StatementRow::amount,
                        StatementRow::balanceAfter, StatementRow::counterparty)
                .containsExactly(
                        tuple(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), new BigDecimal("5000.00"), new BigDecimal("5100.00"), "FIRMA TESTOWA"),
                        tuple(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 4), new BigDecimal("-19.99"), new BigDecimal("5080.01"), "SKLEP TESTOWY"));
        assertThat(first.rows().getFirst().counterpartyAccount()).isEqualTo("PL33109010140000071219812874");
    }

    @Test
    void revolut_countsTheFee_andKeepsProductsApart() {
        List<ParsedStatement> statements = new RevolutCsvParser().parse(REVOLUT);

        assertThat(statements).extracting(ParsedStatement::label, ParsedStatement::currency)
                .containsExactly(tuple("Current", "PLN"), tuple("Savings", "PLN"));
        ParsedStatement current = statements.getFirst();
        assertThat(current.pending()).isEqualTo(1);
        assertThat(current.failed()).extracting(ParsedStatement.RowFailure::reason).containsExactly("TrackIt doesn't know this payment's state");
        assertThat(current.rows()).extracting(StatementRow::amount, StatementRow::balanceAfter, StatementRow::counterparty)
                .containsExactly(tuple(new BigDecimal("100.00"), new BigDecimal("100.00"), "Top-Up by *1234"),
                        tuple(new BigDecimal("-21.00"), new BigDecimal("79.00"), "Anna Nowak"),
                        tuple(new BigDecimal("-9.00"), new BigDecimal("70.00"), "Sklep Testowy"));
        assertThat(BalanceCheck.mismatched(current.rows())).hasValueSatisfying(rows -> assertThat(rows).isEmpty());
    }

    @Test
    void revolut_readsThePolishHeader() {
        String polish = "Rodzaj,Produkt,Data rozpoczęcia,Data zakończenia,Opis,Kwota,Opłata,Waluta,State,Saldo\n" + REVOLUT.substring(REVOLUT.indexOf('\n') + 1);

        assertThat(new RevolutCsvParser().recognises(polish)).isTrue();
        assertThat(new RevolutCsvParser().parse(polish)).hasSize(2);
    }

    @Test
    void parse_listsARowThatCantBeRead_withoutItsValues() {
        ParsedStatement statement = new PkoCsvParser().parse(PKO + "\"2026-12-05\",\"2026-12-05\",\"Przelew\",\"lots\",\"PLN\",\"1\",\"\"\n").getFirst();

        assertThat(statement.rows()).hasSize(3);
        assertThat(statement.failed()).singleElement().satisfies(failure -> {
            assertThat(failure.rowNumber()).isEqualTo(6);
            assertThat(failure.reason()).doesNotContain("lots");
        });
    }

    @Test
    void parse_throwsException_whenNothingIsSettledYet() {
        String header = PKO.substring(0, PKO.indexOf('\n') + 1);
        assertThatThrownBy(() -> new PkoCsvParser().parse(header)).isInstanceOf(StatementFormatException.class)
                .hasMessage("The file has no transactions");
    }
}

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
            new IngCsvParser(), new RevolutCsvParser(), new MillenniumCsvParser(), new PekaoCsvParser(), new AliorCsvParser());

    @Test
    void recognises_isTrueForExactlyOneParser() {
        assertThat(Stream.of(ErsteStatements.THREE_ROWS, MBANK_LIST, MBANK_STATEMENT, PKO, ING, REVOLUT, MILLENNIUM,
                        MILLENNIUM.replace("\",\"", "\"\t\""), PEKAO, ALIOR)
                .map(file -> parsers.stream().filter(parser -> parser.recognises(file)).map(parser -> parser.format().bank()).toList()))
                .containsExactly(List.of("Erste"), List.of("mBank"), List.of("mBank"), List.of("PKO"), List.of("ING"), List.of("Revolut"),
                        List.of("Millennium"), List.of("Millennium"), List.of("Pekao"), List.of("Alior"));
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
    void mbankList_keepsTheBalance_whenTheUserHadItExported() {
        String withBalances = MBANK_LIST.replace("#Kwota;\n", "#Kwota;#Saldo po operacji;\n").replace("-1 022,15 PLN;;", "-1 022,15 PLN;5 571,06 PLN;");

        assertThat(new MbankCsvParser().parse(withBalances).getFirst().rows().getLast().balanceAfter()).isEqualByComparingTo("5571.06");
    }

    @Test
    void pko_findsTheShop_whateverComesFirst_alsoWithTabs() {
        String otherOrder = PKO.replace("Lokalizacja : Adres : SKLEP TESTOWY 12 Miasto : MIASTO Kraj : POLSKA",
                "Lokalizacja: Kraj: POLSKA Miasto: MIASTO Adres: SKLEP TESTOWY 12").replace("\",\"", "\"\t\"");

        assertThat(new PkoCsvParser().recognises(otherOrder)).isTrue();
        assertThat(new PkoCsvParser().parse(otherOrder).getFirst().rows().get(1).counterparty()).isEqualTo("SKLEP TESTOWY 12");
    }

    @Test
    void ing_findsAccountsNamedWithoutTheirCurrency_andReadsQuotesInsideACell() {
        List<ParsedStatement> statements = new IngCsvParser().parse(ING_SEVERAL);

        assertThat(statements).extracting(ParsedStatement::iban).containsExactly("PL11105000997603123456789123", "PL22105000997603123456780000");
        ParsedStatement first = statements.getFirst();
        //With an amount already, but not booked
        assertThat(first.pending()).isEqualTo(1);
        assertThat(first.failed()).isEmpty();
        assertThat(first.rows()).extracting(StatementRow::counterparty, StatementRow::description, StatementRow::amount)
                .containsExactly(tuple("Apteka \"Zdrowie II\"", "Płatność \"kartą\"", new BigDecimal("-30.00")));
    }

    @Test
    void millennium_putsCardsOnTheOnlyAccount_andFindsTheShop() {
        ParsedStatement statement = new MillenniumCsvParser().parse(MILLENNIUM).getFirst();

        assertThat(statement.iban()).isEqualTo("PL11116022020000000012345678");
        assertThat(statement.failed()).isEmpty();
        assertThat(statement.rows()).extracting(StatementRow::bookedOn, StatementRow::madeOn, StatementRow::amount,
                        StatementRow::counterparty, StatementRow::counterpartyAccount)
                .containsExactly(
                        tuple(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), new BigDecimal("2000.00"), "ANNA NOWAK", "PL33109010140000071219812874"),
                        tuple(LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 4), new BigDecimal("-7.00"), "Bank Testowy SA", null),
                        tuple(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 3), new BigDecimal("-19.50"), "SKLEP TESTOWY 12", null));
        assertThat(BalanceCheck.mismatched(statement.rows())).hasValueSatisfying(rows -> assertThat(rows).isEmpty());
    }

    @Test
    void millennium_keepsACardApart_whenItCantBeToldWhoseItIs() {
        String card = MILLENNIUM.lines().filter(line -> !line.startsWith("\"PL11")).collect(java.util.stream.Collectors.joining("\n"));

        assertThat(new MillenniumCsvParser().parse(card)).singleElement().satisfies(statement -> {
            assertThat(statement.iban()).isNull();
            assertThat(statement.label()).isEqualTo("1234 **** **** 5678");
        });
    }

    @Test
    void pekao_tellsTheUsersAccountByTheDirection() {
        ParsedStatement statement = new PekaoCsvParser().parse(PEKAO).getFirst();

        assertThat(statement.iban()).isEqualTo("PL11124000000000000000000001");
        assertThat(statement.failed()).isEmpty();
        assertThat(statement.rows()).extracting(StatementRow::bookedOn, StatementRow::amount, StatementRow::counterparty,
                        StatementRow::counterpartyAccount, StatementRow::description)
                .containsExactly(
                        tuple(LocalDate.of(2026, 12, 10), new BigDecimal("1089.00"), "FIRMA TESTOWA", "PL33109010140000071219812874", "PRZELEW PRZYCHODZĄCY WYNAGRODZENIE"),
                        tuple(LocalDate.of(2026, 12, 11), new BigDecimal("-6.00"), null, null, "OPŁATA PROWIZJA ZA PROWADZENIE RACHUNKU"),
                        tuple(LocalDate.of(2026, 12, 12), new BigDecimal("-14.30"), "SKLEP TESTOWY 12", null, "TRANSAKCJA KARTĄ PŁATNICZĄ *********0000000"));
    }

    @Test
    void alior_countsInTheAccountsCurrency_andKeepsACreditLineApart() {
        List<ParsedStatement> statements = new AliorCsvParser().parse(ALIOR);

        assertThat(statements).extracting(ParsedStatement::iban, ParsedStatement::owner, ParsedStatement::currency)
                .containsExactly(tuple("PL11222233334444555566667777", "Jan Testowy", "PLN"), tuple("PL22333344445555666677778888", "Jan Testowy", "PLN"));
        assertThat(statements.getFirst().rows()).extracting(StatementRow::bookedOn, StatementRow::amount, StatementRow::counterparty)
                .containsExactly(tuple(LocalDate.of(2026, 12, 11), new BigDecimal("4000.00"), "FIRMA TESTOWA SP. Z O.O."),
                        tuple(LocalDate.of(2026, 12, 14), new BigDecimal("-431.27"), "HOTEL TESTOWY"));
        //So it's a move between the user's own accounts
        assertThat(statements.getLast().rows().getFirst().counterpartyAccount()).isEqualTo("PL11222233334444555566667777");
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
        assertThat(new RevolutCsvParser().recognises(polish.replace("zakończenia", "zrealizowania"))).isTrue();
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

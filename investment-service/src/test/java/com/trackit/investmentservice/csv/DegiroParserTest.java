package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.IssueKind;
import com.trackit.investmentservice.model.TransactionType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

//Every value is made up. The layouts are those of DEGIRO's account statement in Polish, English and Dutch.
class DegiroParserTest {

    static final String POLISH = "Data,Czas,Data,Produkt,ISIN,Opis,Kurs,Zmiana,,Saldo,,Identyfikator zlecenia\n";
    private static final String ENGLISH = "Date,Time,Value date,Product,ISIN,Description,FX,Change,,Balance,,Order Id\n";
    private static final String DUTCH = "Datum,Tijd,Valutadatum,Product,ISIN,Omschrijving,FX,Mutatie,,Saldo,,Order Id\n";

    private final DegiroParser parser = new DegiroParser();

    private ParsedFile parse(String text) {
        return parser.parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void parse_readsATrade_itsFeeAndTheCurrencyChangedForIt() {
        ParsedFile file = parse(POLISH + """
                02-03-2026,09:05,02-03-2026,11 TEST SA,PL0000000019,"Kupno 4 11 Test SA@451 PLN (PL0000000019)",,PLN,"-1804,00",PLN,"0,00",abc-1
                02-03-2026,09:05,02-03-2026,11 TEST SA,PL0000000019,DEGIRO Opłata Transakcyjna i/lub opłata stron trzecich,,EUR,"-3,90",EUR,"1,00",abc-1
                02-03-2026,15:55,02-03-2026,TEST INC,US0000000019,FX Credit,"1,0624",USD,"33,90",USD,"0,00",abc-2
                02-03-2026,15:55,02-03-2026,TEST INC,US0000000019,FX Withdrawal,,EUR,"-31,91",EUR,"0,07",abc-2
                02-03-2026,15:55,02-03-2026,TEST INC,US0000000019,"Sprzedaż 1 Test Inc@1.033,9 USD (US0000000019)",,USD,"1.033,90",USD,"0,00",abc-3
                """);

        assertThat(file.getIssues()).isEmpty();
        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getAmount, ParsedTransaction::getCurrency,
                        ParsedTransaction::getIsin, ParsedTransaction::getQuantity, ParsedTransaction::getPrice)
                .containsExactly(
                        tuple(TransactionType.BUY, new BigDecimal("1804.00"), "PLN", "PL0000000019", new BigDecimal("4"), new BigDecimal("451")),
                        tuple(TransactionType.FEE, new BigDecimal("3.90"), "EUR", "PL0000000019", null, null),
                        tuple(TransactionType.CONVERSION_IN, new BigDecimal("33.90"), "USD", null, null, null),
                        tuple(TransactionType.CONVERSION_OUT, new BigDecimal("31.91"), "EUR", null, null, null),
                        tuple(TransactionType.SELL, new BigDecimal("1033.90"), "USD", "US0000000019", new BigDecimal("1"), new BigDecimal("1033.9")));
        ParsedTransaction buy = file.getTransactions().getFirst();
        assertThat(buy.getTransactionDate()).isEqualTo(LocalDate.of(2026, 3, 2));
        assertThat(buy.getTransactionTime()).isEqualTo(LocalTime.of(9, 5));
        assertThat(buy.getInstrumentName()).isEqualTo("11 TEST SA");
    }

    @Test
    void parse_tellsThousandsFromDecimalsByTheAmount_andTurnsPenceIntoPounds() {
        ParsedFile file = parse(ENGLISH + """
                02-03-2026,09:00,02-03-2026,TEST PLC,GB0000000019,"Buy 1,250 Test plc@496 GBX (GB0000000019)",,GBP,"-6,200.00",GBP,1.00,a
                03-03-2026,09:00,03-03-2026,TEST SE,DE0000000019,"Buy 1.250 Test SE@100 EUR (DE0000000019)",,EUR,-125.00,EUR,1.00,b
                """);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getQuantity, ParsedTransaction::getPrice, ParsedTransaction::getPriceCurrency,
                        ParsedTransaction::getAmount)
                .containsExactly(tuple(new BigDecimal("1250"), new BigDecimal("4.96"), "GBP", new BigDecimal("6200.00")),
                        tuple(new BigDecimal("1.250"), new BigDecimal("100"), "EUR", new BigDecimal("125.00")));
    }

    @Test
    void parse_readsMoney_andSkipsMovesBetweenOwnPockets() {
        ParsedFile file = parse(POLISH + """
                10-03-2026,09:00,10-03-2026,,,Depozyt,,PLN,"1000,00",PLN,"1000,00",
                10-03-2026,09:00,10-03-2026,,,flatex Withdrawal,,PLN,"-100,00",PLN,"900,00",
                10-03-2026,09:00,10-03-2026,,,Processed Flatex Withdrawal,,PLN,"100,00",PLN,"900,00",
                10-03-2026,09:00,10-03-2026,FLATEX EURO BANKACCOUNT,NLFLATEXACNT,Degiro Cash Sweep Transfer,,EUR,"-38,15",EUR,"0,00",
                10-03-2026,09:00,10-03-2026,TEST FUND,LU0000000019,"Konwersja funduszu gotówkowego: Zakup 2,8113 przy  0,9746 EUR",,EUR,"-2,74",EUR,"0,00",
                10-03-2026,09:00,10-03-2026,,,"Transfer from your Cash Account at flatexDEGIRO Bank SE: 2.5 EUR",,,,EUR,"0,00",
                10-03-2026,09:00,10-03-2026,TEST INC,US0000000019,Dywidenda,,USD,"10,00",USD,"10,00",
                10-03-2026,09:00,10-03-2026,TEST INC,US0000000019,Podatek Dywidendowy,,USD,"-1,50",USD,"8,50",
                10-03-2026,09:00,10-03-2026,,,Odsetki,,EUR,"-1,20",EUR,"0,00",
                10-03-2026,09:00,10-03-2026,,,DEGIRO Exchange Connection Fee 2026 (Xetra - XET),,EUR,"-2,50",EUR,"0,00",
                10-03-2026,09:00,10-03-2026,TEST PLC,GB0000000019,London/Dublin Stamp Duty,,GBP,"-2,50",GBP,"0,00",a
                10-03-2026,09:00,10-03-2026,TEST INC,US0000000019,"FUZJA: Sprzedaż 120 Old Corp@11,57 USD (KY0000000019)",,USD,"1388,40",USD,"0,00",
                10-03-2026,09:00,10-03-2026,,,Coś nowego,,EUR,"1,00",EUR,"0,00",
                """);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getAmount)
                .containsExactly(tuple(TransactionType.DEPOSIT, new BigDecimal("1000.00")),
                        tuple(TransactionType.WITHDRAWAL, new BigDecimal("100.00")),
                        tuple(TransactionType.DIVIDEND, new BigDecimal("10.00")),
                        tuple(TransactionType.TAX, new BigDecimal("1.50")),
                        tuple(TransactionType.FEE, new BigDecimal("1.20")),
                        tuple(TransactionType.FEE, new BigDecimal("2.50")),
                        tuple(TransactionType.FEE, new BigDecimal("2.50")));
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::rowNumber, ParsedFile.RowIssue::kind)
                .containsExactly(tuple(4, IssueKind.SKIPPED), tuple(5, IssueKind.SKIPPED), tuple(6, IssueKind.SKIPPED),
                        tuple(7, IssueKind.SKIPPED), tuple(13, IssueKind.SKIPPED), tuple(14, IssueKind.UNKNOWN));
        assertThat(file.getIssues()).noneMatch(issue -> issue.reason().contains("nowego"));
    }

    @Test
    void parse_leavesOutADividendThatWasTakenBack() {
        ParsedFile file = parse(POLISH + """
                12-03-2026,09:00,12-03-2026,TEST INC,US0000000019,Dywidenda,,USD,"9,00",USD,"9,00",
                11-03-2026,09:00,11-03-2026,TEST INC,US0000000019,Dywidenda,,USD,"-10,00",USD,"0,00",
                10-03-2026,09:00,10-03-2026,TEST INC,US0000000019,Dywidenda,,USD,"10,00",USD,"10,00",
                """);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getAmount).containsExactly(new BigDecimal("9.00"));
        assertThat(file.getIssues()).hasSize(2);
    }

    @Test
    void parse_readsDutch_andTextThatGoesOnInTheNextRow() {
        ParsedFile file = parse(DUTCH + """
                15-12-2026,16:55,15-12-2026,TEST INC,US0000000019,"Koop 1 @ 33,9",,USD,"-33,90",USD,"-33,90",5925d76b-
                ,,,,,USD,,,,,,b017
                15-12-2026,16:55,15-12-2026,TEST INC,US0000000019,DEGIRO Transactiekosten en/of kosten van derden,,EUR,"-1,00",EUR,"31,98",5925d76b-
                15-12-2026,09:03,14-12-2026,TEST INC,US0000000019,Dividendbelasting,,USD,"-0,07",USD,"0,55",
                15-12-2026,08:37,14-12-2026,,,Valuta Debitering,"1,0613",USD,"-1,36",USD,"0,00",
                15-12-2026,08:37,14-12-2026,,,iDEAL Deposit,,EUR,"27,80",EUR,"1,35",
                15-12-2026,08:37,14-12-2026,,,Reservation iDEAL / Sofort Deposit,,EUR,"-27,80",EUR,"-26,45",
                """);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType)
                .containsExactly(TransactionType.BUY, TransactionType.FEE, TransactionType.TAX, TransactionType.CONVERSION_OUT, TransactionType.DEPOSIT);
        assertThat(file.getIssues()).hasSize(1);
    }

    @Test
    void parse_readsAFileThatAPolishExcelSavedAgain() {
        byte[] saved = (POLISH.replace(',', ';') + "10-03-2026;09:00;10-03-2026;TEST INC;US0000000019;Sprzedaż 2 Test@5 PLN;;PLN;10,00;PLN;1,00;a\n")
                .getBytes(Charset.forName("windows-1250"));

        assertThat(parser.parse(new ByteArrayInputStream(saved)).getTransactions()).extracting(ParsedTransaction::getTransactionType)
                .containsExactly(TransactionType.SELL);
    }

    @Test
    void parse_failsARow_whenThePriceIsntPerShare() {
        ParsedFile file = parse(POLISH + "10-03-2026,09:00,10-03-2026,TEST BOND,PL0000000019,\"Kupno 1000 Bond@98 PLN\",,PLN,\"-980,00\",PLN,\"1,00\",a\n");

        assertThat(file.getTransactions()).isEmpty();
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::reason).containsExactly("The quantity and price don't give the amount");
    }

    @Test
    void parse_saysWhichFileToTake_whenGivenTheListOfTransactions() {
        assertThatThrownBy(() -> parse("Data,Czas,Produkt,ISIN,Giełda referencyjna,Miejsce wykonania,Liczba,Kurs,,Wartość lokalna,,Wartość EUR,Kurs wymiany\n"))
                .isInstanceOf(FileFormatException.class).hasMessageContaining("Account.csv");
        assertThatThrownBy(() -> parse("hello,world\n")).isInstanceOf(FileFormatException.class).hasMessageContaining("DEGIRO");
    }
}

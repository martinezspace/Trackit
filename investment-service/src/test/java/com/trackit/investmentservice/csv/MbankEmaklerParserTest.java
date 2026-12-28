package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.IssueKind;
import com.trackit.investmentservice.model.TransactionType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MbankEmaklerParserTest {

    private final MbankEmaklerParser parser = new MbankEmaklerParser();

    //As eMakler writes them, before the table
    private static final String PREAMBLE = """
            mBank S.A. Bankowość Detaliczna
            www.mBank.pl

            eMAKLER - %s

            #Imię i nazwisko
            Jan Kowalski

            #Nr rachunku mBM
            12345678

            Kryteria wyszukiwania
            #Data od
            01.01.2026
            """;

    private static final String TRADES = PREAMBLE.formatted("Historia transakcji")
            + "Czas transakcji;Papier;Giełda;K/S;Liczba;Kurs;Waluta;Prowizja;Waluta;Wartość;Waluta\n";

    private static final String MONEY = PREAMBLE.formatted("Historia finansowa") + "Data;Opis;Kwota\n";

    private ParsedFile parse(String text, Charset charset) {
        return parser.parse(new ByteArrayInputStream(text.getBytes(charset)));
    }

    private ParsedFile parse(String text) {
        return parse(text, Charset.forName("windows-1250"));
    }

    @Test
    void parse_readsABuy_withTheCommissionInWhatWasPaid() {
        ParsedFile file = parse(TRADES + "06.11.2026 16:48:28;ASML HOLDING;USA-NASDAQ;K;3;1 421,79;USD;48,75;PLN;"
                + "16 811,10;PLN\n");

        assertThat(file.getIssues()).isEmpty();
        ParsedTransaction buy = file.getTransactions().getFirst();
        assertThat(buy.getTransactionType()).isEqualTo(TransactionType.BUY);
        assertThat(buy.getTransactionDate()).isEqualTo(LocalDate.of(2026, 11, 6));
        assertThat(buy.getTransactionTime()).isEqualTo(LocalTime.of(16, 48, 28));
        assertThat(buy.getTicker()).isEqualTo("ASML.US");
        assertThat(buy.getIsin()).isEqualTo("USN070592100");
        assertThat(buy.getInstrumentName()).isEqualTo("ASML HOLDING");
        assertThat(buy.getQuantity()).isEqualByComparingTo("3");
        assertThat(buy.getPrice()).isEqualByComparingTo("1421.79");
        assertThat(buy.getPriceCurrency()).isEqualTo("USD");
        assertThat(buy.getAmount()).isEqualByComparingTo("16859.85");
        assertThat(buy.getCurrency()).isEqualTo("PLN");
        assertThat(buy.getFee()).isEqualByComparingTo("48.75");
    }

    @Test
    void parse_readsASale_lessTheCommission() {
        ParsedFile file = parse(TRADES + "29.05.2026 15:54:02;NETFLIX INC;USA-NASDAQ;S;16;85,70;USD;14,42;PLN;"
                + "4 974,03;PLN\n");

        ParsedTransaction sale = file.getTransactions().getFirst();
        assertThat(sale.getTransactionType()).isEqualTo(TransactionType.SELL);
        assertThat(sale.getTicker()).isEqualTo("NFLX.US");
        assertThat(sale.getAmount()).isEqualByComparingTo("4959.61");
    }

    @Test
    void parse_givesEachPartOfAnOrderItsOwnId_whenTheyFilledAtTheSameTime() {
        ParsedFile file = parse(TRADES
                + "24.02.2026 17:42:41;NETFLIX INC;USA-NASDAQ;K;3;76,94;USD;0,00;PLN;826,36;PLN\n"
                + "24.02.2026 17:42:41;NETFLIX INC;USA-NASDAQ;K;6;76,94;USD;14,00;PLN;1 652,72;PLN\n");

        List<ParsedTransaction> parts = file.getTransactions();
        assertThat(parts).hasSize(2);
        assertThat(parts.get(0).getExternalId()).isNotEqualTo(parts.get(1).getExternalId());
        assertThat(parts.get(0).getFee()).isNull();
        //The same file read again gives the same IDs, so it isn't imported twice
        assertThat(parse(TRADES + "24.02.2026 17:42:41;NETFLIX INC;USA-NASDAQ;K;3;76,94;USD;0,00;PLN;826,36;PLN\n")
                .getTransactions().getFirst().getExternalId()).isEqualTo(parts.get(0).getExternalId());
    }

    @Test
    void parse_importsAnUnknownShareByItsName_asAStock() {
        ParsedFile file = parse(TRADES + "02.03.2026 10:00:00;TESTCO;WWA-GPW;K;1;250,00;PLN;5,00;PLN;250,00;PLN\n"
                + "02.03.2026 10:00:00;CDPROJEKT;WWA-GPW;K;1;250,00;PLN;5,00;PLN;250,00;PLN\n");

        ParsedTransaction buy = file.getTransactions().getFirst();
        assertThat(buy.getTicker()).isNull();
        assertThat(buy.getIsin()).isNull();
        assertThat(buy.getInstrumentName()).isEqualTo("TESTCO");
        assertThat(buy.getInstrumentType()).isEqualTo(InstrumentType.STOCK);
        //One from the list of the Warsaw exchange
        assertThat(file.getTransactions().get(1).getTicker()).isEqualTo("CDR.PL");
    }

    @Test
    void parse_failsARow_whenTheCommissionIsInAnotherCurrency() {
        ParsedFile file = parse(TRADES + "06.11.2026 18:11:13;UBER;USA-NYSE;K;2;69,36;USD;3,50;USD;546,92;PLN\n");

        assertThat(file.getTransactions()).isEmpty();
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::kind).containsExactly(IssueKind.FAILED);
    }

    @Test
    void parse_readsDeposits_andSkipsMoneySetAsideForOrders() {
        ParsedFile file = parse(MONEY
                + "28.01.2026 19:25:05;Odblokowanie środków pod zlecenie nr 1 (całkowita realizacja);28,09\n"
                + "28.01.2026 19:24:43;Blokada środków pod zlecenie kupna nr 1;-2 133,37\n"
                + "29.05.2026 19:19:49;NOT: 2 ZLC: 3 PW: US81762P1021 Doblok. śr.;-227,57\n"
                + "28.01.2026 18:52:01;WYC.BK: 597978 POZ: 1770489 IKE od 00000000 JAN KOWALSKI UL. PROSTA 1;2 355,00\n");

        assertThat(file.getTransactions()).hasSize(1);
        ParsedTransaction deposit = file.getTransactions().getFirst();
        assertThat(deposit.getTransactionType()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(deposit.getExternalId()).isEqualTo("deposit-597978-1770489");
        assertThat(deposit.getAmount()).isEqualByComparingTo("2355.00");
        assertThat(deposit.getTransactionDate()).isEqualTo(LocalDate.of(2026, 1, 28));
        assertThat(deposit.getInstrumentName()).isNull();
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::reason)
                .containsOnly("Money set aside for an order isn't a transaction").hasSize(3);
    }

    @Test
    void parse_skipsOperationsItDoesntKnow_withoutKeepingTheirDescription() {
        ParsedFile file = parse(MONEY + "01.03.2026 10:00:00;DYWIDENDA NETFLIX;12,34\n");

        assertThat(file.getTransactions()).isEmpty();
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::kind, ParsedFile.RowIssue::reason)
                .containsExactly(tuple(IssueKind.UNKNOWN, "This is a kind of row TrackIt doesn't know"));
    }

    @Test
    void parse_numbersRowsAsLinesOfTheFile() {
        ParsedFile file = parse(MONEY + "01.03.2026 10:00:00;Blokada środków pod zlecenie kupna nr 1;-1,00\n");

        //The header is on line 15
        assertThat(file.getIssues().getFirst().rowNumber()).isEqualTo(16);
    }

    @Test
    void parse_readsAFileSavedAgainAsUtf8() {
        ParsedFile file = parse(MONEY + "28.01.2026 18:52:01;WYC.BK: 1 POZ: 2 IKE;100,00\n", StandardCharsets.UTF_8);

        assertThat(file.getTransactions()).hasSize(1);
    }

    @Test
    void parse_refusesTheOrderHistory_becauseMarketOrdersHaveNoPrice() {
        String orders = PREAMBLE.formatted("Historia zleceń")
                + "Stan;Papier;Giełda;K/S;Liczba zlecona;Liczba zrealizowana;Limit ceny;Walute;Limit aktywacji;"
                + "Data zlecenia\n";

        assertThatThrownBy(() -> parse(orders))
                .isInstanceOf(FileFormatException.class)
                .hasMessageContaining("order history");
    }

    @Test
    void parse_refusesAnotherFile() {
        assertThatThrownBy(() -> parse("Action,Time,ISIN\n"))
                .isInstanceOf(FileFormatException.class)
                .hasMessageContaining("eMakler");
    }
}

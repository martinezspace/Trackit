package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.IssueKind;
import com.trackit.investmentservice.model.TransactionType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.CONVERSION_IN;
import static com.trackit.investmentservice.model.TransactionType.CONVERSION_OUT;
import static com.trackit.investmentservice.model.TransactionType.DEPOSIT;
import static com.trackit.investmentservice.model.TransactionType.DIVIDEND;
import static com.trackit.investmentservice.model.TransactionType.FEE;
import static com.trackit.investmentservice.model.TransactionType.INTEREST;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static com.trackit.investmentservice.model.TransactionType.TAX;
import static com.trackit.investmentservice.model.TransactionType.WITHDRAWAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

//Every amount is made up. The layouts are those of the brokerage houses' files, as open-source tools read them.
class PolishBrokersParserTest {

    private static final Charset WINDOWS = Charset.forName("windows-1250");

    private static ParsedFile parse(CsvParser parser, String text, Charset charset) {
        return parser.parse(new ByteArrayInputStream(text.getBytes(charset)));
    }

    private static BigDecimal of(String number) {
        return new BigDecimal(number);
    }

    @Test
    void bossa_readsTrades_withTheTickerOfOnesItKnows() {
        ParsedFile file = parse(new BossaParser(), """
                data;papier;isin;-;ilość;cena;wartość;prowizja;po prowizji;waluta
                25.02.2026 10:00:00;KGHM;PLKGHM000017;K;10;150,50;1505,00;5,00;1510,00;PLN
                26.02.2026 10:00:00;TESTCO-NC;PLTESTC00012;S;1000;1,20;1 200,00;4,80;1195,20;PLN
                27.02.2026 10:00:00;TST0628;PLO123400012;K;5;98,50;4925,00;9,00;4934,00;PLN
                """, WINDOWS);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getIsin, ParsedTransaction::getTicker,
                        ParsedTransaction::getInstrumentName, ParsedTransaction::getQuantity, ParsedTransaction::getPrice, ParsedTransaction::getAmount)
                .containsExactly(tuple(BUY, "PLKGHM000017", "KGH.PL", "KGHM", of("10"), of("150.50"), of("1510.00")),
                        tuple(SELL, "PLTESTC00012", null, "TESTCO-NC", of("1000"), of("1.20"), of("1195.20")));
        assertThat(file.getTransactions().getFirst().getFee()).isEqualByComparingTo("5");
        //A bond's price is in percent, so it would count ten times too little
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::rowNumber, ParsedFile.RowIssue::kind)
                .containsExactly(tuple(4, IssueKind.FAILED));
    }

    @Test
    void bossa_readsMoney_andSaysWhatItCantRead() {
        ParsedFile file = parse(new BossaParser(), """
                data;tytuł operacji;szczegóły;kwota;waluta
                2026-01-02;Przelew do DM BOŚ;;10000,00;PLN
                2026-01-03;Zwrot nadpłaty - przekroczony limit wpłat na IKE/IKZE;;-466,24;PLN
                2026-01-04;Wypłata dywidendy KGHM;;30,00;PLN
                2026-01-05;Wypłata dywidendy netto TST 73% PLN;;12,00;PLN
                2026-01-06;Wymiana waluty PLN/USD 3.5713;;-357,13;PLN
                2026-01-06;Wymiana waluty PLN/USD 3.5713;;100,00;USD
                2026-01-07;Opłata za prowadzenie rachunku;;-5,00;PLN
                2026-01-08;Zwrot prowizji;;1,50;PLN
                2026-01-09;Rozliczenie transakcji K;;-100,00;PLN
                2026-01-10;Zapisy na akcje TESTCO S.A. SERIA G;;-1000,00;PLN
                2026-01-11;Wykup akcji TESTCO;;500,00;PLN
                2026-01-12;Coś nowego Jan Kowalski;;500,00;PLN
                """, StandardCharsets.UTF_8);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getAmount,
                        ParsedTransaction::getCurrency, ParsedTransaction::getInstrumentName, ParsedTransaction::getIsin)
                .containsExactly(tuple(DEPOSIT, of("10000.00"), "PLN", null, null), tuple(WITHDRAWAL, of("466.24"), "PLN", null, null),
                        tuple(DIVIDEND, of("30.00"), "PLN", "KGHM", "PLKGHM000017"), tuple(DIVIDEND, of("12.00"), "PLN", "TST", null),
                        tuple(CONVERSION_OUT, of("357.13"), "PLN", null, null), tuple(CONVERSION_IN, of("100.00"), "USD", null, null),
                        tuple(FEE, of("5.00"), "PLN", null, null), tuple(INTEREST, of("1.50"), "PLN", null, null));
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::rowNumber, ParsedFile.RowIssue::kind)
                .containsExactly(tuple(10, IssueKind.SKIPPED), tuple(11, IssueKind.FAILED), tuple(12, IssueKind.FAILED), tuple(13, IssueKind.UNKNOWN));
        assertThat(file.getIssues()).noneMatch(issue -> issue.reason().contains("Kowalski"));
    }

    @Test
    void pko_readsTheNewAndTheOldReport_withoutCancelledTradesAndTheSums() {
        ParsedFile file = parse(new PkoBrokerParser(), """
                \uFEFFCzas zawarcia;Walor;Giełda;Waluta notowania;Oferta;Ilość;Kurs;Waluta Kurs;Wartość;Waluta Wartość;Prowizja;Waluta Prowizja;Numer transakcji;Status zlecenia;Data rozliczenia;Id zlecenia;Kwota nieopłacona;Waluta Kwota nieopłacona;Kurs przewalutowania
                14-01-2026 16:23:06;PKNORLEN;WWA;PLN;Kupno;100;150,00;PLN;15000,00;PLN;28,50;PLN;Z1;Zrealizowane;16-01-2026;1;;PLN;
                15-01-2026 16:07:40;TESTCO;WWA;PLN;Sprzedaż;1.000;1,60;PLN;1 600,00;PLN;12,20;PLN;Z2;Zrealizowane;19-01-2026;2;;PLN;
                16-01-2026 14:07:47;PKNORLEN;WWA;PLN;Sprzedaż;22;60,00;PLN;1320,00;PLN;2,51;PLN;Z3;Unieważnione;20-01-2026;3;;PLN;
                ;;;;;1122;211,60;;17920,00;PLN;43,21;PLN;;;;;;;
                """, StandardCharsets.UTF_8);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getTicker, ParsedTransaction::getIsin,
                        ParsedTransaction::getQuantity, ParsedTransaction::getAmount, ParsedTransaction::getInstrumentType)
                .containsExactly(tuple(BUY, "PKN.PL", "PLPKN0000018", of("100"), of("15028.50"), InstrumentType.STOCK),
                        tuple(SELL, null, null, of("1000"), of("1587.80"), InstrumentType.STOCK));
        assertThat(file.getTransactions().getFirst().getTransactionDate().atTime(file.getTransactions().getFirst().getTransactionTime()))
                .isEqualTo(LocalDateTime.of(2026, 1, 14, 16, 23, 6));
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::rowNumber, ParsedFile.RowIssue::kind).containsExactly(tuple(4, IssueKind.SKIPPED));

        ParsedFile old = parse(new PkoBrokerParser(), """
                Czas zawarcia;Walor(Portfel);Oferta;Ilość;Kurs;Kurs - waluta;Wartość;Wartość - waluta;Prowizja;Prowizja - waluta;Nr.transakcji;Data rozliczenia;Kwota nieopłacona;Status zlecenia;ID zlecenia;Giełda;Kurs przewalutowania;
                2021-10-06 16:26:34;TESTCO-NC;S;22;20,00;PLN;440,00;PLN;1,72;PLN;Z4;2021-10-08;Nie dotyczy;Wykonane;4;POL-GPW;;
                """, StandardCharsets.UTF_8);
        assertThat(old.getIssues()).isEmpty();
        assertThat(old.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getAmount, ParsedTransaction::getTransactionDate)
                .containsExactly(tuple(SELL, of("438.28"), LocalDate.of(2021, 10, 6)));
    }

    @Test
    void ing_readsTrades_withAndWithoutAHeader() {
        ParsedFile file = parse(new IngBrokerParser(), """
                29-08-2023 14:25:33;843790613;ETFSP500;Kupno;35;190,20;6\u00a0657,00;24.63;6\u00a0681,63
                07-07-2025 09:01:15;940383149;PZU;Sprzedaż;8;61,36;490,88;0.00;490,88
                07-07-2025 09:01:15;940383149;PZU;Sprzedaż;8;61,36;490,88;0.00;490,88
                """, WINDOWS);

        assertThat(file.getIssues()).isEmpty();
        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getIsin,
                        ParsedTransaction::getInstrumentType, ParsedTransaction::getQuantity, ParsedTransaction::getAmount)
                .containsExactly(tuple(BUY, "LU0496786574", InstrumentType.ETF, of("35"), of("6681.63")),
                        tuple(SELL, "PLPZU0000011", InstrumentType.STOCK, of("8"), of("490.88")),
                        tuple(SELL, "PLPZU0000011", InstrumentType.STOCK, of("8"), of("490.88")));
        //Two parts of one order can be alike in everything
        assertThat(file.getTransactions()).extracting(ParsedTransaction::getExternalId).doesNotHaveDuplicates();

        ParsedFile old = parse(new IngBrokerParser(), """
                Data transakcji;Numer zlecenia;Papier;Kierunek;Ilość;Kurs;Wartość;Prowizja;Wartość z prowizją
                28-12-2020 09-00-00;627022729;CDPROJEKT;Kupno;37;265,00;9805,00;0,00;9805,00
                """, WINDOWS);
        assertThat(old.getTransactions()).extracting(ParsedTransaction::getTicker, ParsedTransaction::getAmount)
                .containsExactly(tuple("CDR.PL", of("9805.00")));
    }

    @Test
    void ing_readsMoney_onlyWhatTheTradesDontHave() {
        ParsedFile file = parse(new IngBrokerParser(), """
                1;24-08-2026;;Saldo końcowe;;0.00;PLN
                2;30-07-2025;Wpłaty/wypłaty;"Blokada;PZE/1/Z 1 NA PL00000000000000000000000000";-8770.63;0.00;PLN
                3;29-07-2025;Transakcje;Rozliczenie transakcji sprzedaży nr 1 do zlecenia 2, PLPKN0000018, 78 x 83,84;6515.32;6515.32;PLN
                4;28-05-2025;Dywidendy;DVCA Dywidenda pieniężna GB00B1YKG049: 360 x 0,08 GBP - rozliczenie;28.80;140.04;GBP
                5;28-05-2025;Dywidendy;Anulata: DVCA Dywidenda pieniężna GB00B1YKG049: 360 x 0,08 GBP - rozliczenie;-25.92;111.24;GBP
                6;28-05-2025;Dywidendy;DVCA Dywidenda pieniężna GB00B1YKG049: 360 x 0,08 GBP - rozliczenie;25.92;137.16;GBP
                7;20-12-2024;Dywidendy;DVCA Dywidenda pieniężna PLPKN0000018: 105 x 4,15 PLN - podatek;-83.00;5618.99;PLN
                8;20-12-2024;Dywidendy;DVCA Dywidenda pieniężna PLPKN0000018: 105 x 4,15 PLN - rozliczenie;435.75;5701.99;PLN
                9;19-12-2024;;LAP1 Wykup przymusowy GB00B1YKG049: 1.360 x 2,35 GBP - rozliczenie;3196.00;1086.12;GBP
                10;27-11-2024;Blokady pod zlecenia;Blokada pod zlecenie kupna 898494523, PLBCT0000020, 1500 x 1.4000;-2107.77;7644.36;PLN
                11;27-11-2024;Wpłaty/wypłaty;WPL/1/Zasilenie rachunku;58000.00;82052.22;PLN
                12;26-11-2024;Inne;Coś nowego Jan Kowalski;1.00;82052.22;PLN
                13;01-07-2023;;Saldo początkowe;;554.50;PLN
                """, WINDOWS);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getAmount,
                        ParsedTransaction::getCurrency, ParsedTransaction::getIsin, ParsedTransaction::getInstrumentName)
                .containsExactly(tuple(WITHDRAWAL, of("8770.63"), "PLN", null, null), tuple(DIVIDEND, of("28.80"), "GBP", "GB00B1YKG049", null),
                        tuple(TAX, of("83.00"), "PLN", "PLPKN0000018", "PKNORLEN"), tuple(DIVIDEND, of("435.75"), "PLN", "PLPKN0000018", "PKNORLEN"),
                        tuple(SELL, of("3196.00"), "GBP", "GB00B1YKG049", null), tuple(DEPOSIT, of("58000.00"), "PLN", null, null));
        assertThat(file.getTransactions().get(4).getQuantity()).isEqualByComparingTo("1360");
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::rowNumber, ParsedFile.RowIssue::kind)
                .containsExactly(tuple(3, IssueKind.SKIPPED), tuple(5, IssueKind.SKIPPED), tuple(6, IssueKind.SKIPPED),
                        tuple(10, IssueKind.SKIPPED), tuple(12, IssueKind.UNKNOWN));
    }

    @Test
    void parse_refusesAnotherBrokersFile() {
        String other = "Date,Ticker,Type,Quantity\n2026-01-01,TST,BUY,1\n";
        assertThatThrownBy(() -> parse(new BossaParser(), other, WINDOWS)).isInstanceOf(FileFormatException.class).hasMessageContaining("BOSSA");
        assertThatThrownBy(() -> parse(new PkoBrokerParser(), other, WINDOWS)).isInstanceOf(FileFormatException.class).hasMessageContaining("PKO");
        assertThatThrownBy(() -> parse(new IngBrokerParser(), other, WINDOWS)).isInstanceOf(FileFormatException.class).hasMessageContaining("ING");
    }

    @Test
    void warsawNames_findAShare_alsoWithTheMarketInItsName() {
        assertThat(WarsawNames.of("KGHM").isin()).isEqualTo("PLKGHM000017");
        assertThat(WarsawNames.of("HUUUGE-C").ticker()).isEqualTo("HUG.PL");
        assertThat(WarsawNames.of("TESTCO")).isNull();
    }
}

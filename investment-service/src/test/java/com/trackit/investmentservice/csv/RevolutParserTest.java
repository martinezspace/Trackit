package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.IssueKind;
import com.trackit.investmentservice.model.TransactionType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

//Every value is made up. The layout is that of the account statement of Revolut's investments.
class RevolutParserTest {

    private static final String HEADER = "Date,Ticker,Type,Quantity,Price per share,Total Amount,Currency,FX Rate\n";

    private final RevolutParser parser = new RevolutParser();

    private ParsedFile parse(String text) {
        return parser.parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void parse_readsTrades_whicheverWayNumbersAreWritten() {
        ParsedFile file = parse(HEADER
                + "2026-03-02T23:30:10.514Z,TST,BUY - MARKET,1.5,$52.07,$78.11,USD,1.0665\n"
                + "2026-03-03T13:30:00.797Z,TST,SELL - LIMIT,\"1,000\",$402.13,\"$402,130.00\",USD,1.1241\n"
                + "2026-03-04T07:29:03.333Z,FND,BUY - MARKET,\"0,76672417\",€26.09,€20,EUR,1\n");

        assertThat(file.getIssues()).isEmpty();
        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getTicker, ParsedTransaction::getInstrumentName,
                        ParsedTransaction::getQuantity, ParsedTransaction::getAmount, ParsedTransaction::getPriceCurrency)
                .containsExactly(tuple(TransactionType.BUY, "TST.US", "TST", new BigDecimal("1.5"), new BigDecimal("78.11"), "USD"),
                        tuple(TransactionType.SELL, "TST.US", "TST", new BigDecimal("1000"), new BigDecimal("402130.00"), "USD"),
                        tuple(TransactionType.BUY, "FND", "FND", new BigDecimal("0.76672417"), new BigDecimal("20"), "EUR"));
        //Half past eleven at night in UTC is the next day in Poland
        assertThat(file.getTransactions().getFirst().getTransactionDate()).isEqualTo(LocalDate.of(2026, 3, 3));
    }

    @Test
    void parse_readsMoney_andSaysWhatItLeavesOut() {
        ParsedFile file = parse(HEADER
                + "2026-03-02T08:23:08.459586Z,,CASH WITHDRAWAL,,,-$30.93,USD,1.1019\n"
                + "2026-03-02T08:23:08.459586Z,,CASH TOP-UP,,,$5.22,USD,1.1055\n"
                + "2026-03-02T08:23:08.459586Z,TST,DIVIDEND,,,$0.08,USD,1.1179\n"
                + "2026-03-02T08:23:08.459586Z,,CUSTODY FEE,,,-$0.01,USD,1.18\n"
                + "2026-03-02T08:23:08.459586Z,TST,TRANSFER FROM REVOLUT TRADING LTD TO REVOLUT SECURITIES EUROPE UAB,0.2,,$0,USD,1.1\n"
                + "2026-03-02T08:23:08.459586Z,TST,STOCK SPLIT,0.16,,$0,USD,0.09\n"
                + "2026-03-02T08:23:08.459586Z,TST,SOMETHING NEW,0.16,,$0,USD,0.09\n");

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getAmount)
                .containsExactly(tuple(TransactionType.WITHDRAWAL, new BigDecimal("30.93")), tuple(TransactionType.DEPOSIT, new BigDecimal("5.22")),
                        tuple(TransactionType.DIVIDEND, new BigDecimal("0.08")), tuple(TransactionType.FEE, new BigDecimal("0.01")));
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::rowNumber, ParsedFile.RowIssue::kind)
                .containsExactly(tuple(6, IssueKind.SKIPPED), tuple(7, IssueKind.SKIPPED), tuple(8, IssueKind.UNKNOWN));
    }

    @Test
    void parse_refusesTheStatementOfTheBankAccount() {
        assertThatThrownBy(() -> parse("Type,Product,Started Date,Completed Date,Description,Amount,Fee,Currency,State,Balance\n"))
                .isInstanceOf(FileFormatException.class).hasMessageContaining("Revolut");
    }
}

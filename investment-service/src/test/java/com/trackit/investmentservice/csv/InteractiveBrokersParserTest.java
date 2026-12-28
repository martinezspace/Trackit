package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.IssueKind;
import com.trackit.investmentservice.model.TransactionType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

//Every value is made up. The layout is that of an activity statement.
class InteractiveBrokersParserTest {

    static final String START = """
            Statement,Header,Field Name,Field Value
            Statement,Data,Period,"January 1, 2026 - December 31, 2026"
            Account Information,Header,Field Name,Field Value
            Account Information,Data,Base Currency,PLN
            """;
    private static final String TRADES = "Trades,Header,DataDiscriminator,Asset Category,Currency,Symbol,Date/Time,Quantity,T. Price,"
            + "C. Price,Proceeds,Comm/Fee,Basis,Realized P/L,MTM P/L,Code\n";
    static final String INSTRUMENTS = """
            Financial Instrument Information,Header,Asset Category,Symbol,Description,Conid,Security ID,Underlying,Listing Exch,Multiplier,Type,Code
            Financial Instrument Information,Data,Stocks,"TST, TSTB",TEST COMPANY,1,US0000000019,TST,NASDAQ,1,COMMON,
            Financial Instrument Information,Data,Stocks,FND,TEST FUND ACC,2,IE00B0000008,FND,LSEETF,1,ETF,
            """;

    private final InteractiveBrokersParser parser = new InteractiveBrokersParser();

    private ParsedFile parse(String text) {
        return parser.parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void parse_readsTrades_andFindsWhatTheSymbolStandsFor() {
        ParsedFile file = parse(START + TRADES
                + "Trades,Data,Order,Stocks,USD,TSTB,\"2026-03-02, 18:30:00\",\"1,000\",1.5,1.5,-1500,-1.05,1501.05,0,0,O\n"
                + "Trades,Data,Trade,Stocks,USD,TSTB,\"2026-03-02, 18:30:00\",\"1,000\",1.5,1.5,-1500,-1.05,1501.05,0,0,O\n"
                + "Trades,Data,Order,Stocks,USD,FND,\"2026-03-03, 10:00:00\",-2,100,100,200,-1,0,0,0,C\n"
                + "Trades,SubTotal,,Stocks,USD,FND,,-2,,,200,-1,0,0,0,\n"
                + "Trades,Data,Order,Equity and Index Options,USD,TST 1,\"2026-03-03, 10:00:00\",-1,5,5,500,-1,0,0,0,O\n" + INSTRUMENTS);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getIsin,
                        ParsedTransaction::getInstrumentName, ParsedTransaction::getInstrumentType, ParsedTransaction::getQuantity,
                        ParsedTransaction::getAmount, ParsedTransaction::getFee)
                .containsExactly(
                        tuple(TransactionType.BUY, "US0000000019", "TEST COMPANY", null, new BigDecimal("1000"), new BigDecimal("1501.05"), new BigDecimal("1.05")),
                        tuple(TransactionType.SELL, "IE00B0000008", "TEST FUND ACC", InstrumentType.ETF, new BigDecimal("2"), new BigDecimal("199"), new BigDecimal("1")));
        //Half past six in New York is already the next day in Poland
        assertThat(file.getTransactions().getFirst().getTransactionDate()).isEqualTo(LocalDate.of(2026, 3, 3));
        assertThat(file.getTransactions().getFirst().getTransactionTime()).isEqualTo(LocalTime.of(0, 30));
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::kind, ParsedFile.RowIssue::reason)
                .containsExactly(tuple(IssueKind.SKIPPED, "'Equity and Index Options' isn't supported yet"));
    }

    @Test
    void parse_readsACurrencyConversion_withItsCommissionInTheAccountsCurrency() {
        ParsedFile file = parse(START + TRADES.replace("Comm/Fee", "Comm in PLN")
                + "Trades,Data,Order,Forex,PLN,USD.PLN,\"2026-03-02, 10:00:00\",\"1,000\",3.9,,-3900,-7.5,,,0,\n");

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getAmount, ParsedTransaction::getCurrency)
                .containsExactly(tuple(TransactionType.CONVERSION_OUT, new BigDecimal("3900"), "PLN"),
                        tuple(TransactionType.CONVERSION_IN, new BigDecimal("1000"), "USD"),
                        tuple(TransactionType.FEE, new BigDecimal("7.5"), "PLN"));
        assertThat(file.getTransactions()).extracting(ParsedTransaction::getExternalId).doesNotHaveDuplicates();
    }

    @Test
    void parse_readsMoney_andLeavesOutWhatWasTakenBack() {
        ParsedFile file = parse(START + """
                Deposits & Withdrawals,Header,Currency,Settle Date,Description,Amount
                Deposits & Withdrawals,Data,PLN,2026-01-05,Electronic Fund Transfer,5000
                Deposits & Withdrawals,Data,Total,,,5000
                Dividends,Header,Currency,Date,Description,Amount
                Dividends,Data,USD,2026-02-15,TST(US0000000019) Cash Dividend USD 0.09 per Share (Ordinary Dividend),1.8
                Dividends,Data,USD,2026-02-15,TST(US0000000019) Cash Dividend USD 0.09 per Share - Reversal (Ordinary Dividend),-1.8
                Dividends,Data,USD,2026-02-15,TST (US0000000019) Cash Dividend USD 0.10 per Share (Ordinary Dividend),2
                Withholding Tax,Header,Currency,Date,Description,Amount,Code
                Withholding Tax,Data,USD,2026-02-15,TST(US0000000019) Cash Dividend USD 0.10 per Share - US Tax,-0.3,
                Withholding Tax,Data,Total,,,-0.3,
                Interest,Header,Currency,Date,Description,Amount
                Interest,Data,USD,2026-02-04,USD Credit Interest for Jan-2026,1.23
                Interest,Data,USD,2026-02-04,USD Debit Interest for Jan-2026,-2.5
                Fees,Header,Subtitle,Currency,Date,Description,Amount
                Fees,Data,Other Fees,USD,2026-02-04,Market data,-10
                Something New,Header,Currency,Date,Description,Amount
                Something New,Data,USD,2026-02-04,Whatever,-10
                Cash Report,Header,Currency Summary,Currency,Total,Securities,Futures
                Cash Report,Data,Starting Cash,USD,1,1,0
                """ + INSTRUMENTS);

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, ParsedTransaction::getAmount, ParsedTransaction::getIsin)
                .containsExactly(tuple(TransactionType.DEPOSIT, new BigDecimal("5000"), null),
                        tuple(TransactionType.DIVIDEND, new BigDecimal("2"), "US0000000019"),
                        tuple(TransactionType.TAX, new BigDecimal("0.3"), "US0000000019"),
                        tuple(TransactionType.INTEREST, new BigDecimal("1.23"), null),
                        tuple(TransactionType.FEE, new BigDecimal("2.5"), null),
                        tuple(TransactionType.FEE, new BigDecimal("10"), null));
        assertThat(file.getIssues()).extracting(ParsedFile.RowIssue::kind)
                .containsExactly(IssueKind.SKIPPED, IssueKind.SKIPPED, IssueKind.UNKNOWN);
    }

    @Test
    void parse_givesWhatTheBrokerListsAsHeld_byIsin() {
        ParsedFile file = parse(START + """
                Open Positions,Header,DataDiscriminator,Asset Category,Currency,Symbol,Quantity,Mult,Cost Price,Cost Basis,Close Price,Value,Unrealized P/L,Code
                Open Positions,Data,Summary,Stocks,USD,TST,"1,000",1,1.5,1500,2,2000,500,
                Open Positions,Data,Lot,Stocks,USD,TST,"1,000",1,1.5,1500,2,2000,500,
                Open Positions,Total,,Stocks,USD,,,,,1500,,2000,500,
                """ + INSTRUMENTS);

        assertThat(file.getListedHoldings()).containsExactly(new ParsedFile.ListedHolding(6, "US0000000019", "TST", new BigDecimal("1000")));
    }

    @Test
    void parse_refusesAnotherFile() {
        assertThatThrownBy(() -> parse("Buy/Sell,TradeDate,ISIN\nBUY,20260522,US0000000019\n"))
                .isInstanceOf(FileFormatException.class).hasMessageContaining("activity statement from Interactive Brokers");
    }
}

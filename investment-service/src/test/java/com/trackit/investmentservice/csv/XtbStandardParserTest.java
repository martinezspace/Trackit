package com.trackit.investmentservice.csv;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import com.trackit.investmentservice.model.IssueKind;
import com.trackit.investmentservice.model.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class XtbStandardParserTest {

    private XtbStandardParser parser;

    @BeforeEach
    void setUp() {
        parser = new XtbStandardParser();
    }

    // Helper — builds in-memory .xlsx matching XTB Cash Operations structure
    private InputStream buildXlsx(Object[][] dataRows) throws Exception {
        Workbook workbook = new XSSFWorkbook();

        // Sheet 1: Closed Positions (ignored by parser)
        workbook.createSheet("Closed Positions");

        // Sheet 2: Cash Operations
        Sheet sheet = workbook.createSheet("Cash Operations");

        // Create date cell style — required so DateUtil.isCellDateFormatted() returns true
        CellStyle dateStyle = workbook.createCellStyle();
        CreationHelper createHelper = workbook.getCreationHelper();
        dateStyle.setDataFormat(
                createHelper.createDataFormat().getFormat("yyyy-mm-dd hh:mm:ss"));

        // Rows 0-3: metadata
        for (int i = 0; i < 4; i++) {
            sheet.createRow(i);
        }

        // Row 4: headers
        Row header = sheet.createRow(4);
        header.createCell(0).setCellValue("Type");
        header.createCell(1).setCellValue("Ticker");
        header.createCell(2).setCellValue("Instrument");
        header.createCell(3).setCellValue("Time");
        header.createCell(4).setCellValue("Amount");
        header.createCell(5).setCellValue("ID");
        header.createCell(6).setCellValue("Comment");
        header.createCell(7).setCellValue("Product");
        header.createCell(8).setCellValue("Position ID");

        // Data rows starting at row 5
        for (int i = 0; i < dataRows.length; i++) {
            Row row = sheet.createRow(5 + i);
            Object[] data = dataRows[i];
            row.createCell(0).setCellValue((String) data[0]); // type
            row.createCell(1).setCellValue((String) data[1]); // ticker
            row.createCell(2).setCellValue((String) data[2]); // instrument

            // Date cell — must have date style so DateUtil recognises it
            Cell dateCell = row.createCell(3);
            dateCell.setCellStyle(dateStyle);
            dateCell.setCellValue(LocalDateTime.parse((String) data[3]));

            if (data[4] != null) row.createCell(4).setCellValue((Double) data[4]); // amount
            row.createCell(5).setCellValue((String) data[5]); // ID
            row.createCell(6).setCellValue((String) data[6]); // comment
            row.createCell(7).setCellValue("My Trades");
            if (data.length > 7) row.createCell(8).setCellValue((String) data[7]);
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        workbook.close();
        return new ByteArrayInputStream(out.toByteArray());
    }

    // BUY transactions
    @Test
    void parse_returnsStockPurchase() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {{
                "Stock purchase", "AAPL.US", "Apple",
                "2024-03-18T14:46:46", -7043.75, "ID123",
                "OPEN BUY 43 @ 177.45"
        }});

        List<ParsedTransaction> result = parser.parse(xlsx).getTransactions();

        assertThat(result).hasSize(1);
        ParsedTransaction t = result.get(0);
        assertThat(t.getTransactionType()).isEqualTo(TransactionType.BUY);
        assertThat(t.getTicker()).isEqualTo("AAPL.US");
        assertThat(t.getInstrumentName()).isEqualTo("Apple");
        assertThat(t.getIsin()).isNull();
        assertThat(t.getQuantity()).isEqualByComparingTo(new BigDecimal("43"));
        assertThat(t.getPrice()).isEqualByComparingTo(new BigDecimal("177.45"));
        assertThat(t.getAmount()).isEqualByComparingTo(new BigDecimal("7043.75"));
        assertThat(t.getPriceCurrency()).isEqualTo("USD");
        // The file does not name the account's currency
        assertThat(t.getCurrency()).isNull();
        assertThat(t.getExternalId()).isEqualTo("ID123");
    }

    @Test
    void parse_returnsPartialFillBuy_usesFirstNumber() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {{
                "Stock purchase", "FB2A.DE", "Meta",
                "2026-03-27T16:27:50", -129.92, "ID456",
                "OPEN BUY 0.284/14.3522 @ 457.45"
        }});

        List<ParsedTransaction> result = parser.parse(xlsx).getTransactions();

        assertThat(result).hasSize(1);
        // Should use first number 0.284, not total 14.3522
        assertThat(result.get(0).getQuantity())
                .isEqualByComparingTo(new BigDecimal("0.284"));
    }

    // SELL transactions
    @Test
    void parse_returnsStockSell() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {{
                "Stock sell", "QDVE.DE", "S&P 500 IT Sector",
                "2026-03-27T16:27:18", 6692.31, "ID789",
                "CLOSE BUY 207 @ 32.330"
        }});

        List<ParsedTransaction> result = parser.parse(xlsx).getTransactions();

        assertThat(result).hasSize(1);
        ParsedTransaction t = result.get(0);
        assertThat(t.getTransactionType()).isEqualTo(TransactionType.SELL);
        assertThat(t.getQuantity()).isEqualByComparingTo(new BigDecimal("207"));
        assertThat(t.getPrice()).isEqualByComparingTo(new BigDecimal("32.330"));
        assertThat(t.getAmount()).isEqualByComparingTo(new BigDecimal("6692.31"));
    }

    @Test
    void parse_returnsPartialFillSell_usesFirstNumber() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {{
                "Stock sell", "AAPL.US", "Apple",
                "2024-04-15T13:32:22", 7000.50, "ID999",
                "CLOSE BUY 43/43.3639 @ 174.14"
        }});

        List<ParsedTransaction> result = parser.parse(xlsx).getTransactions();

        assertThat(result).hasSize(1);
        // Should use first number 43, not total 43.3639
        assertThat(result.get(0).getQuantity())
                .isEqualByComparingTo(new BigDecimal("43"));
    }

    // DIVIDEND transactions
    @Test
    void parse_returnsDividend() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {{
                "Dividend", "FB2A.DE", "Meta",
                "2026-03-26T10:57:01", 6.51, "DIV001",
                "FB2A.DE USD 0.5250/ SHR"
        }});

        List<ParsedTransaction> result = parser.parse(xlsx).getTransactions();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTransactionType()).isEqualTo(TransactionType.DIVIDEND);
        assertThat(result.get(0).getAmount()).isEqualByComparingTo(new BigDecimal("6.51"));
    }

    // Skipped rows
    @Test
    void parse_returnsDepositWithdrawalAndTax() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {
                {"Deposit", "", "", "2024-01-01T10:00:00", 1000.0, "DEP001", ""},
                {"Withdrawal", "", "", "2024-01-02T10:00:00", -500.0, "WIT001", ""},
                {"Withholding tax", "FB2A.DE", "Meta", "2026-03-26T10:57:01", -0.98, "TAX001", "FB2A.DE USD WHT 15%"}
        });

        List<ParsedTransaction> result = parser.parse(xlsx).getTransactions();

        assertThat(result).extracting(ParsedTransaction::getTransactionType)
                .containsExactly(TransactionType.DEPOSIT, TransactionType.WITHDRAWAL, TransactionType.TAX);
        assertThat(result.get(0).getInstrumentName()).isNull();
        assertThat(result.get(1).getAmount()).isEqualByComparingTo("500");
        assertThat(result.get(2).getTicker()).isEqualTo("FB2A.DE");
    }

    @Test
    void parse_reportsRowsItCannotImport() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {
                {"Swap", "", "", "2024-01-01T10:00:00", -1.0, "S1", ""},
                {"Stock purchase", "AAPL.US", "Apple", "2024-01-01T10:00:00", -100.0, "B1", "no details"},
                {"Dividend", "AAPL.US", "Apple", "2024-01-01T10:00:00", -2.0, "D1", "correction"}
        });

        assertThat(parser.parse(xlsx).getIssues()).containsExactly(
                new ParsedFile.RowIssue(6, IssueKind.UNKNOWN, "'Swap' is a kind of row TrackIt doesn't know"),
                new ParsedFile.RowIssue(7, IssueKind.FAILED, "The comment has no quantity and price"),
                new ParsedFile.RowIssue(8, IssueKind.SKIPPED, "Corrections aren't supported yet"));
    }

    @Test
    void parse_leavesPriceCurrencyUnknown_forLondon() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {{
                "Stock purchase", "VOD.UK", "Vodafone", "2024-01-01T10:00:00", -100.0, "B1", "OPEN BUY 100 @ 70.5"
        }});

        assertThat(parser.parse(xlsx).getTransactions().get(0).getPriceCurrency()).isNull();
    }

    // Multiple rows mixed
    @Test
    void parse_returnsEveryTransaction_fromMixedRows() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {
                {"Stock purchase", "AAPL.US", "Apple",
                        "2024-03-18T14:46:46", -7043.75, "ID001",
                        "OPEN BUY 43 @ 177.45"},
                {"Deposit", "", "", "2024-01-01T10:00:00", 5000.0, "DEP001", ""},
                {"Stock sell", "AAPL.US", "Apple",
                        "2024-04-15T13:32:22", 7000.50, "ID002",
                        "CLOSE BUY 43 @ 174.14"},
                {"Withholding tax", "FB2A.DE", "Meta",
                        "2026-03-26T10:57:01", -0.98, "TAX001",
                        "FB2A.DE USD WHT 15%"}
        });

        List<ParsedTransaction> result = parser.parse(xlsx).getTransactions();

        assertThat(result).extracting(ParsedTransaction::getTransactionType).containsExactly(
                TransactionType.BUY, TransactionType.DEPOSIT, TransactionType.SELL, TransactionType.TAX);
    }

    // Empty file
    @Test
    void parse_returnsEmptyList_whenNoDataRows() throws Exception {
        InputStream xlsx = buildXlsx(new Object[0][]);
        List<ParsedTransaction> result = parser.parse(xlsx).getTransactions();
        assertThat(result).isEmpty();
    }

    //Layout of exports since 2026
    @Test
    void parse_readsQuantity_whenCommentNamesTheTicker() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {
                {"Stock purchase", "AAPL.US", "Apple", "2026-03-18T14:46:46", -100.0, "B1", "OPEN BUY AAPL.US 0.5 @ 200.00"},
                {"Stock purchase", "AAPL.US", "Apple", "2026-03-18T14:46:46", -200.0, "B2", "OPEN BUY AAPL.US 1/1.5 @ 200.00"},
                {"Stock sell", "3CP.DE", "Xiaomi", "2026-03-18T14:46:46", 50.0, "S1", "CLOSE BUY 3CP.DE 10/12.5 @ 5.00"}
        });

        ParsedFile file = parser.parse(xlsx);

        assertThat(file.getIssues()).isEmpty();
        assertThat(file.getTransactions()).extracting(t -> t.getQuantity().toPlainString())
                .containsExactly("0.5", "1", "10");
        assertThat(file.getTransactions().get(2).getPrice()).isEqualByComparingTo("5");
    }

    //Exports since December 2026
    @Test
    void parse_readsTrades_underTheirNewNames() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {
                {"Stocks/ETF purchase", "META.US", "Meta", "2026-12-19T14:46:46", -600.0, "B1", "OPEN BUY META.US 1 @ 600.00"},
                {"Stocks/ETF sale", "FB2A.DE", "Meta", "2026-12-19T14:46:46", 1200.0, "S1", "CLOSE BUY FB2A.DE 1/2.5 @ 600.00"}
        });

        ParsedFile file = parser.parse(xlsx);

        assertThat(file.getIssues()).isEmpty();
        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType, t -> t.getQuantity().toPlainString())
                .containsExactly(tuple(TransactionType.BUY, "1"), tuple(TransactionType.SELL, "1"));
    }

    @Test
    void parse_readsInterestAndTaxes_underTheirNewNames() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {
                {"Free-funds interest", "", "", "2026-01-01T10:00:00", 2.0, "I1", ""},
                {"Free funds interest", "", "", "2026-01-01T10:00:00", 2.0, "I2", ""},
                {"Free funds interest tax", "", "", "2026-01-01T10:00:00", -0.4, "T1", ""},
                {"Tax IFTT", "SAN.ES", "Santander", "2026-01-01T10:00:00", -0.2, "T2", ""}
        });

        assertThat(parser.parse(xlsx).getTransactions()).extracting(ParsedTransaction::getTransactionType)
                .containsExactly(TransactionType.INTEREST, TransactionType.INTEREST, TransactionType.TAX, TransactionType.TAX);
    }

    @Test
    void parse_countsRetirementPayments_asMoneyInOrOut() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][]{
                {"IKZE deposit", "", "", "2026-01-01T10:00:00", -500.0, "T1", "Transfer out operation on account with id 1"},
                {"IKZE deposit", "", "", "2026-01-01T10:00:00", 500.0, "T2", "Transfer in operation on account with id 1"},
                {"IKE deposit", "", "", "2026-01-01T10:00:00", 700.0, "T3", ""}
        });

        ParsedFile file = parser.parse(xlsx);

        assertThat(file.getIssues()).isEmpty();
        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType)
                .containsExactly(TransactionType.WITHDRAWAL, TransactionType.DEPOSIT, TransactionType.DEPOSIT);
    }

    @Test
    void parse_countsTransfersBetweenAccounts_asMoneyInOrOut() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {
                {"Transfer", "", "", "2026-01-01T10:00:00", -500.0, "T1", "Currency conversion"},
                {"Transfer", "", "", "2026-01-01T10:00:00", 540.0, "T2", "Currency conversion"}
        });

        assertThat(parser.parse(xlsx).getTransactions()).extracting(ParsedTransaction::getTransactionType)
                .containsExactly(TransactionType.WITHDRAWAL, TransactionType.DEPOSIT);
    }

    @Test
    void parse_explainsRowsThatChangeNothing() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {
                {"Subaccount transfer", "", "", "2026-01-01T10:00:00", -500.0, "T1", ""},
                {"Total", "", "", "2026-01-01T10:00:00", 540.0, "", ""}
        });

        assertThat(parser.parse(xlsx).getIssues()).containsExactly(
                new ParsedFile.RowIssue(6, IssueKind.SKIPPED, "Moves inside the same account don't change it"),
                new ParsedFile.RowIssue(7, IssueKind.SKIPPED, "The total isn't a transaction"));
    }

    //An account without any transactions has a total without an amount
    @Test
    void parse_skipsTheTotal_whenItsAmountIsEmpty() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {{"Total", "", "", "2026-01-01T10:00:00", null, "", ""}});

        assertThat(parser.parse(xlsx).getIssues()).containsExactly(
                new ParsedFile.RowIssue(6, IssueKind.SKIPPED, "The total isn't a transaction"));
    }

    //The file is in UTC. This one was on 1 January in Poland, in another tax year.
    @Test
    void parse_returnsPolishDateAndTime() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {
                {"Deposit", "", "", "2025-12-31T23:30:00", 10.0, "D1", ""}
        });

        ParsedTransaction deposit = parser.parse(xlsx).getTransactions().get(0);
        assertThat(deposit.getTransactionDate()).isEqualTo("2026-01-01");
        assertThat(deposit.getTransactionTime()).isEqualTo("00:30:00");
    }

    @Test
    void parse_readsWhichPurchaseWasSold() throws Exception {
        InputStream xlsx = buildXlsx(new Object[][] {
                {"Stock purchase", "AAPL.US", "Apple", "2026-03-18T14:46:46", -100.0, "B1", "OPEN BUY 1 @ 100", "777"},
                {"Stock sell", "AAPL.US", "Apple", "2026-03-19T14:46:46", 110.0, "S1", "CLOSE BUY 1 @ 110", "777"},
                {"Stock purchase", "AAPL.US", "Apple", "2026-03-20T14:46:46", -100.0, "B2", "OPEN BUY 1 @ 100"}
        });

        assertThat(parser.parse(xlsx).getTransactions()).extracting(ParsedTransaction::getPositionId)
                .containsExactly("777", "777", null);
    }

    //Shares moved from another broker

    @Test
    void parse_readsMovedShares_fromWhatWasSoldAndWhatIsLeft() throws Exception {
        List<ParsedTransaction> result = parser.parse(withPositions(
                new Object[][]{
                        {"Moved fund", "FND.DE", "BUY", 3.0, 100.0, "2024-03-03T15:00:00", 300.0, "77"},
                        {"Moved fund", "FND.DE", "BUY", 0.5, 100.0, "2024-03-03T15:00:00", 50.0, "77"}},
                new Object[][]{
                        {"Moved fund", "FND.DE", "", 1.5, 180.0, 100.0, null, 30.0},
                        {"77", "FND.DE", "BUY", 1.5, 180.0, 100.0, "2024-03-03T15:00:00", 30.0}}))
                .getTransactions();

        assertThat(result).hasSize(2);
        ParsedTransaction moved = result.get(1);
        assertThat(moved.getTransactionType()).isEqualTo(TransactionType.TRANSFER_IN);
        assertThat(moved.getExternalId()).isEqualTo("position-77");
        assertThat(moved.getPositionId()).isEqualTo("77");
        assertThat(moved.getInstrumentName()).isEqualTo("Moved fund");
        assertThat(moved.getQuantity()).isEqualByComparingTo("5");
        assertThat(moved.getPrice()).isEqualByComparingTo("100");
        //350 for what was sold, and 180 minus the 30 earned on the rest
        assertThat(moved.getAmount()).isEqualByComparingTo("500");
        assertThat(moved.getTransactionDate()).isEqualTo("2024-03-03");
    }

    @Test
    void parse_leavesOutPositionsThatWereBought_orAreOlderThanTheFile() throws Exception {
        ParsedFile file = parser.parse(withPositions(
                new Object[][]{
                        {"Bought here", "SHR.DE", "BUY", 1.0, 50.0, "2024-03-01T10:00:00", 50.0, "11"},
                        {"Bought earlier", "OLD.DE", "BUY", 1.0, 50.0, "2023-01-01T10:00:00", 50.0, "12"}},
                new Object[][]{}));

        assertThat(file.getTransactions()).extracting(ParsedTransaction::getTransactionType)
                .containsExactly(TransactionType.BUY);
        assertThat(file.getIssues()).isEmpty();
    }

    @Test
    void parse_takesPurchasesUnderTheirNewName_forPurchasesAtXtb() throws Exception {
        Workbook workbook = WorkbookFactory.create(withPositions(new Object[][]{},
                new Object[][]{{"11", "SHR.DE", "BUY", 1.0, 50.0, 50.0, "2024-03-01T10:00:00", 0.0}}));
        workbook.getSheet("Cash Operations").getRow(5).getCell(0).setCellValue("Stocks/ETF purchase");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);

        assertThat(parser.parse(new ByteArrayInputStream(out.toByteArray())).getTransactions())
                .extracting(ParsedTransaction::getTransactionType).containsExactly(TransactionType.BUY);
    }

    //What XTB lists as held now, to check an import against

    @Test
    void parse_listsWhatIsHeld_fromOpenPositions() throws Exception {
        ParsedFile file = parser.parse(withPositions(new Object[][]{}, new Object[][]{
                {"Some share", "SHR.DE", "", 3.5, 175.0, 50.0, null, 0.0},
                {"11", "SHR.DE", "BUY", 1.0, 50.0, 50.0, "2024-03-01T10:00:00", 0.0},
                {"12", "SHR.DE", "BUY", 2.5, 125.0, 50.0, "2024-03-02T10:00:00", 0.0},
                {"13", "SHR.DE", "SELL", 1.0, 50.0, 50.0, "2024-03-02T10:00:00", 0.0}}));

        assertThat(file.getListedHoldings()).extracting(ParsedFile.ListedHolding::ticker, h -> h.quantity().toPlainString())
                .containsExactly(tuple("SHR.DE", "1.0"), tuple("SHR.DE", "2.5"));
    }

    @Test
    void parse_listsNothing_whenThereIsNoListOfOpenPositions() throws Exception {
        ParsedFile file = parser.parse(buildXlsx(new Object[][]{
                {"Deposit", "", "", "2024-01-01T10:00:00", 100.0, "D1", ""}}));

        assertThat(file.getListedHoldings()).isNull();
    }

    //One purchase at XTB itself, and the two sheets with positions
    private InputStream withPositions(Object[][] closed, Object[][] open) throws Exception {
        Workbook workbook = WorkbookFactory.create(buildXlsx(new Object[][]{{"Stock purchase", "SHR.DE", "Share",
                "2024-03-01T10:00:00", -50.0, "ID1", "OPEN BUY 1 @ 50", "11"}}));
        fill(workbook.getSheet("Closed Positions"), List.of("Instrument", "Ticker", "Type", "Volume", "Open Price",
                "Open Time (UTC)", "Purchase Value", "Position ID"), closed);
        fill(workbook.createSheet("Open Positions"), List.of("Instrument/Position", "Ticker", "Type", "Volume", "Value",
                "Open price", "Open time (UTC)", "Gross Profit"), open);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        return new ByteArrayInputStream(out.toByteArray());
    }

    private void fill(Sheet sheet, List<String> columns, Object[][] rows) {
        Row header = sheet.createRow(2);
        for (int i = 0; i < columns.size(); i++) header.createCell(i).setCellValue(columns.get(i));
        for (int r = 0; r < rows.length; r++) {
            Row row = sheet.createRow(3 + r);
            for (int i = 0; i < rows[r].length; i++) {
                if (rows[r][i] instanceof Double number) row.createCell(i).setCellValue(number);
                else if (rows[r][i] != null) row.createCell(i).setCellValue((String) rows[r][i]);
            }
        }
    }
}

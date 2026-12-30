package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.HoldingResponseDTO;
import com.trackit.investmentservice.dto.ImportBatchResponseDTO;
import com.trackit.investmentservice.dto.ImportIssueResponseDTO;
import com.trackit.investmentservice.dto.InvestmentTransactionResponseDTO;
import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.NbpClient;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

//A whole import against a real database: file in, transactions and holdings out
//These tests really save, unlike the ones that roll back, so they get a database of their own.
//Sharing one made other tests fail or pass depending on which ran first.
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:tc:postgresql:16-alpine:///importflow?TC_TMPFS=/var/lib/postgresql/data:rw&logServerErrorDetail=false")
class ImportFlowTest {

    private static final String HEADER = "Action,Time,ISIN,Ticker,Name,Notes,ID,No. of shares,Price / share,"
            + "Currency (Price / share),Exchange rate,Total,Currency (Total)\n";

    @Autowired
    private ImportService importService;
    @Autowired
    private ImportMatchService importMatchService;
    @Autowired
    private ImportBatchService importBatchService;
    @Autowired
    private InvestmentAccountRepository accountRepository;
    @Autowired
    private InvestmentTransactionRepository transactionRepository;
    @Autowired
    private org.springframework.transaction.support.TransactionTemplate inTransaction;
    @Autowired
    private com.trackit.investmentservice.mapper.InvestmentTransactionMapper transactionMapper;

    @Autowired
    private HoldingService holdingService;
    @Autowired
    private InvestmentAccountService investmentAccountService;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ImportRecoveryJob importRecoveryJob;
    @Autowired
    private FxRateUpdateJob fxRateUpdateJob;

    @MockitoBean
    private FileStorageService fileStorageService;
    @MockitoBean
    private NbpClient nbpClient;

    private final UUID userId = UUID.randomUUID();
    private UUID accountId;
    //Instruments are shared between users, so each test uses its own
    private String isin;

    @BeforeEach
    void setUp() {
        //Exchange rates are the one thing these tests share with each other
        jdbcTemplate.update("DELETE FROM fx_rates");
        InvestmentAccount account = new InvestmentAccount();
        account.setUserId(userId);
        account.setAccountType(AccountType.BROKERAGE);
        account.setBrokerName("Trading212");
        account.setCurrency("EUR");
        accountId = accountRepository.save(account).getId();
        isin = "US" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }

    @Test
    void import_savesTradesDepositsAndReasons() {
        ImportBatchResponseDTO batch = importCsv(
                "Deposit,2024-01-01 10:00:00,,,,,D1,,,,,1000.00,EUR\n"
                        + "Stop buy,2024-01-02 10:00:00," + isin + ",AMD,Advanced Micro Devices,,B1,2,170.00,USD,1.08,315.28,EUR\n"
                        + "Transfer in,2024-01-03 10:00:00," + isin + ",AMD,Advanced Micro Devices,,C1,1,170.00,USD,1.08,157.41,EUR\n");

        assertThat(batch.getStatus()).isEqualTo("COMPLETED");
        assertThat(counts(batch)).containsExactly(2, 0, 1, 0);

        List<InvestmentTransactionResponseDTO> saved = transactions();
        assertThat(saved).extracting(InvestmentTransactionResponseDTO::getTransactionType)
                .containsExactlyInAnyOrder("DEPOSIT", "BUY");
        InvestmentTransactionResponseDTO buy = saved.stream()
                .filter(t -> t.getTransactionType().equals("BUY")).findFirst().orElseThrow();
        assertThat(buy.getCurrency()).isEqualTo("EUR");
        assertThat(buy.getPriceCurrency()).isEqualTo("USD");
        assertThat(buy.getInstrumentTicker()).isEqualTo("AMD");

        List<ImportIssueResponseDTO> issues = importBatchService.getIssues(
                UUID.fromString(batch.getId()), accountId, userId);
        assertThat(issues).hasSize(1);
        assertThat(issues.get(0).getRowNumber()).isEqualTo(4);
        assertThat(issues.get(0).getReason()).contains("Moving shares from another broker");
    }

    @Test
    void import_usesTheListingThatIsTradedMost_whileThereAreNoPrices() {
        String london = "Market buy,2024-01-02 10:00:00," + isin + ",CSPX,S&P 500,,L1,1,500.00,USD,1.08,460.00,EUR\n";
        importCsv(london);
        assertThat(primaryListing()).isEqualTo("CSPX USD");

        importCsv(london
                + "Market buy,2024-02-02 10:00:00," + isin + ",SXR8,S&P 500,,G1,1,460.00,EUR,1,460.00,EUR\n"
                + "Market buy,2024-03-02 10:00:00," + isin + ",SXR8,S&P 500,,G2,1,460.00,EUR,1,460.00,EUR\n");
        assertThat(primaryListing()).isEqualTo("SXR8 EUR");

        //Once there are prices, other people's numbers depend on it
        jdbcTemplate.update("""
                INSERT INTO prices (id, listing_id, price_date, close_price, currency, source, created_at)
                SELECT gen_random_uuid(), l.id, DATE '2024-03-04', 470, 'EUR', 'TEST', now()
                FROM listings l JOIN instruments i ON i.id = l.instrument_id WHERE i.isin = ? AND l.is_primary""", isin);
        importCsv("Market buy,2024-04-02 10:00:00," + isin + ",CSPX,S&P 500,,L2,1,500.00,USD,1.08,460.00,EUR\n"
                + "Market buy,2024-04-03 10:00:00," + isin + ",CSPX,S&P 500,,L3,1,500.00,USD,1.08,460.00,EUR\n");
        assertThat(primaryListing()).isEqualTo("SXR8 EUR");
    }

    private String primaryListing() {
        return jdbcTemplate.queryForObject("""
                SELECT l.ticker || ' ' || l.currency FROM listings l JOIN instruments i ON i.id = l.instrument_id
                WHERE i.isin = ? AND l.is_primary""", String.class, isin);
    }

    @Test
    void import_warnsAboutUnknownRows_andSharesHeldDifferentlyThanXtbLists() throws Exception {
        String ticker = "T" + isin.substring(2, 8) + ".US";
        byte[] file = xtbFile(
                new Object[][]{
                        {"Stocks/ETF purchase", ticker, "Some share", -300.0, "B1", "OPEN BUY " + ticker + " 3 @ 100.00"},
                        //Unknown, so the sale is missing and the account holds 3
                        {"Stocks/ETF selling", ticker, "Some share", 100.0, "S1", "CLOSE BUY " + ticker + " 1 @ 100.00"}},
                new Object[][]{{"1", ticker, "BUY", 2.0}, {"2", "NONE" + isin.substring(2, 6) + ".US", "BUY", 1.0}});

        ImportBatchResponseDTO batch = importFile(BrokerFormat.XTB_STANDARD, "xtb.xlsx", file);

        assertThat(batch.getStatus()).isEqualTo("COMPLETED");
        assertThat(batch.getUnknownCount()).isEqualTo(1);
        assertThat(batch.getMismatchCount()).isEqualTo(2);
        assertThat(importBatchService.getIssues(UUID.fromString(batch.getId()), accountId, userId))
                .extracting(ImportIssueResponseDTO::getKind, ImportIssueResponseDTO::getInstrumentName)
                .containsExactlyInAnyOrder(tuple("UNKNOWN", null), tuple("MISMATCH", "Some share"), tuple("MISMATCH", null));
    }

    @Test
    void import_findsNothingWrong_whenTheAccountHoldsWhatXtbLists() throws Exception {
        String ticker = "T" + isin.substring(2, 8) + ".US";
        byte[] file = xtbFile(
                new Object[][]{
                        {"Stock purchase", ticker, "Some share", -300.0, "B1", "OPEN BUY " + ticker + " 3 @ 100.00"},
                        {"Stocks/ETF sale", ticker, "Some share", 100.0, "S1", "CLOSE BUY " + ticker + " 1 @ 100.00"}},
                new Object[][]{{"1", ticker, "BUY", 2.0}});

        ImportBatchResponseDTO batch = importFile(BrokerFormat.XTB_STANDARD, "xtb.xlsx", file);

        assertThat(batch.getUnknownCount()).isZero();
        assertThat(batch.getMismatchCount()).isZero();
    }

    @Test
    void import_countsDuplicatesSeparately_whenRepeated() {
        String rows = buy("B1") + buy("B2");
        importCsv(rows);

        ImportBatchResponseDTO second = importCsv(rows + buy("B3"));

        assertThat(counts(second)).containsExactly(1, 2, 0, 0);
        assertThat(transactions()).hasSize(3);
    }

    @Test
    void cancel_undoesAFinishedImport_andItCanBeRepeated() {
        ImportBatchResponseDTO first = importCsv(buy("B1") + buy("B2"));
        assertThat(onlyHolding().getQuantity()).isEqualTo("2");

        importBatchService.cancelBatch(UUID.fromString(first.getId()), accountId, userId);
        assertThat(transactions()).isEmpty();
        assertThat(holdingService.getAllHoldingsForAccount(accountId, userId)).isEmpty();

        ImportBatchResponseDTO second = importCsv(buy("B1") + buy("B2"));
        assertThat(counts(second)).containsExactly(2, 0, 0, 0);
        assertThat(onlyHolding().getQuantity()).isEqualTo("2");
    }

    @Test
    void cancel_stopsARunningImport() {
        //Cancelled after it started, but before the first row is saved
        UUID[] batchId = new UUID[1];
        String content = HEADER + buy("B1") + buy("B2") + buy("B3");
        when(fileStorageService.uploadFile(any(), any(), any())).thenReturn("key");
        when(fileStorageService.downloadFile("key")).thenAnswer(call -> {
            await().until(() -> batchId[0] != null);
            importBatchService.cancelBatch(batchId[0], accountId, userId);
            return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
        });

        batchId[0] = UUID.fromString(importService.initiateImport(userId, accountId, BrokerFormat.TRADING212_STANDARD,
                new MockMultipartFile("file", "t212.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8)), null).getId());

        await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(10)).until(() ->
                importBatchService.getBatchById(batchId[0], accountId, userId).getStatus().equals("CANCELLED"));
        assertThat(transactions()).isEmpty();
    }

    @Test
    void recoveryJob_unblocksTheAccount_whenAnImportWasInterrupted() {
        ImportBatchResponseDTO batch = importCsv(buy("B1"));
        //As if the service had restarted halfway
        jdbcTemplate.update("UPDATE import_batches SET status = 'PROCESSING', last_progress_at = now() - interval '1 hour' "
                + "WHERE id = ?", UUID.fromString(batch.getId()));

        importRecoveryJob.failStuckImports();

        ImportBatchResponseDTO failed = importBatchService.getBatchById(UUID.fromString(batch.getId()), accountId, userId);
        assertThat(failed.getStatus()).isEqualTo("FAILED");
        assertThat(failed.getFailureReason()).contains("interrupted");
        assertThat(counts(importCsv(buy("B1") + buy("B2")))).containsExactly(1, 1, 0, 0);
    }

    @Test
    void import_savesOtherRows_whenOneIsRejectedByTheDatabase() {
        String withoutQuantity = "Market buy,2024-01-02 10:00:00," + isin + ",AMD,AMD,,B0,0,170.00,USD,1,10.00,EUR\n";

        ImportBatchResponseDTO batch = importCsv(withoutQuantity + buy("B1"));

        assertThat(counts(batch)).containsExactly(1, 0, 0, 1);
    }

    @Test
    void import_failsWithReason_whenFileIsFromAnotherBroker() {
        ImportBatchResponseDTO batch = importFile("Data,Kwota\n2024-01-01,10\n");

        assertThat(batch.getStatus()).isEqualTo("FAILED");
        assertThat(batch.getFailureReason()).contains("Trading 212");
        assertThat(transactions()).isEmpty();
    }

    @Test
    void import_stillWorksWithoutNbp_andFillsInPlnLater() {
        when(nbpClient.getRates(any(), any())).thenThrow(new IllegalStateException("NBP is down"));

        assertThat(importCsv(buy("B1")).getStatus()).isEqualTo("COMPLETED");
        HoldingResponseDTO holding = onlyHolding();
        assertThat(holding.getTotalInvested()).isEqualTo("160.00");
        assertThat(holding.getTotalInvestedPln()).isNull();

        doAnswer(call -> List.of(
                new FxRate("EUR", LocalDate.of(2024, 1, 1), new BigDecimal("4.50")),
                new FxRate("EUR", LocalDate.now(), new BigDecimal("4.40"))))
                .when(nbpClient).getRates(any(), any());
        fxRateUpdateJob.update();

        assertThat(onlyHolding().getTotalInvestedPln()).isEqualTo("720.00");
    }

    @Test
    void update_rebuildsLots_whenTheyAreMissing() {
        importCsv(buy("B1"));
        jdbcTemplate.update("DELETE FROM lots");
        assertThat(holdingService.getAllHoldingsForAccount(accountId, userId)).isEmpty();

        fxRateUpdateJob.update();

        assertThat(onlyHolding().getTotalInvested()).isEqualTo("160.00");
    }

    private HoldingResponseDTO onlyHolding() {
        List<HoldingResponseDTO> holdings = holdingService.getAllHoldingsForAccount(accountId, userId);
        assertThat(holdings).hasSize(1);
        return holdings.get(0);
    }

    private String buy(String id) {
        return "Market buy,2024-01-02 10:00:00," + isin + ",AMD,AMD,," + id + ",1,170.00,USD,1,160.00,EUR\n";
    }

    //An XTB export: cash operations a day apart from 2 January 2024, and the open positions with their volumes
    private byte[] xtbFile(Object[][] operations, Object[][] open) throws Exception {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat("yyyy-mm-dd hh:mm:ss"));
            Sheet cash = workbook.createSheet("Cash Operations");
            header(cash, "Type", "Ticker", "Instrument", "Time", "Amount", "ID", "Comment", "Position ID");
            for (int i = 0; i < operations.length; i++) {
                Row row = cash.createRow(1 + i);
                Object[] values = operations[i];
                row.createCell(0).setCellValue((String) values[0]);
                row.createCell(1).setCellValue((String) values[1]);
                row.createCell(2).setCellValue((String) values[2]);
                Cell time = row.createCell(3);
                time.setCellStyle(dateStyle);
                time.setCellValue(LocalDate.of(2024, 1, 2 + i).atTime(10, 0));
                row.createCell(4).setCellValue((Double) values[3]);
                row.createCell(5).setCellValue((String) values[4]);
                row.createCell(6).setCellValue((String) values[5]);
                row.createCell(7).setCellValue("1");
            }
            Sheet positions = workbook.createSheet("Open Positions");
            header(positions, "Instrument/Position", "Ticker", "Type", "Volume");
            for (int i = 0; i < open.length; i++) {
                Row row = positions.createRow(1 + i);
                for (int c = 0; c < 3; c++) row.createCell(c).setCellValue((String) open[i][c]);
                row.createCell(3).setCellValue((Double) open[i][3]);
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private static void header(Sheet sheet, String... names) {
        Row row = sheet.createRow(0);
        for (int i = 0; i < names.length; i++) row.createCell(i).setCellValue(names[i]);
    }

    private List<Integer> counts(ImportBatchResponseDTO batch) {
        return List.of(batch.getNewCount(), batch.getDuplicateCount(), batch.getSkippedCount(), batch.getFailedCount());
    }

    private List<InvestmentTransactionResponseDTO> transactions() {
        return inTransaction.execute(status -> transactionRepository
                .findByAccount_IdAndCancelledAtIsNull(accountId).stream()
                .map(transactionMapper::toResponseDTO)
                .toList());
    }

    @Test
    void deleteAccount_removesItWithEverythingImportedIntoIt_andTheFiles() {
        importCsv("Deposit,2024-01-01 10:00:00,,,,,D1,,,,,1000.00,EUR\n"
                + "Market buy,2024-01-02 10:00:00," + isin + ",AMD,Advanced Micro Devices,,B1,2,170.00,USD,1.08,315.28,EUR\n"
                + "Transfer in,2024-01-03 10:00:00," + isin + ",AMD,Advanced Micro Devices,,C1,1,170.00,USD,1.08,157.41,EUR\n");
        Integer lots = jdbcTemplate.queryForObject("SELECT count(*) FROM lots WHERE account_id = ?", Integer.class, accountId);
        assertThat(lots).isEqualTo(1);

        investmentAccountService.deleteAccount(accountId, userId);

        assertThat(accountRepository.findById(accountId)).isEmpty();
        for (String table : List.of("transactions", "lots", "lot_sales", "import_batches")) {
            assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM " + table + " WHERE account_id = ?",
                    Integer.class, accountId)).as(table).isZero();
        }
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM import_issues i WHERE NOT EXISTS "
                + "(SELECT 1 FROM import_batches b WHERE b.id = i.batch_id)", Integer.class)).isZero();
        verify(fileStorageService).deleteFile("key");
    }

    @Test
    void deleteAccount_isRefused_whileAnImportRuns() {
        jdbcTemplate.update("INSERT INTO import_batches (id, account_id, format, filename, status, s3_key, "
                + "last_progress_at, created_at) VALUES (?, ?, 'TRADING212_STANDARD', 'f.csv', 'PROCESSING', 'k', now(), now())",
                UUID.randomUUID(), accountId);

        assertThatThrownBy(() -> investmentAccountService.deleteAccount(accountId, userId))
                .isInstanceOf(IllegalStateException.class);
        assertThat(accountRepository.findById(accountId)).isPresent();
    }

    @Test
    void import_readsTheSameShareFromInteractiveBrokersAndDegiro_andAFileAgainAddsNothing() {
        String share = "US" + String.format("%010d", Math.abs(UUID.randomUUID().getMostSignificantBits() % 10_000_000_000L));
        byte[] interactiveBrokers = ("""
                Statement,Header,Field Name,Field Value
                Trades,Header,DataDiscriminator,Asset Category,Currency,Symbol,Date/Time,Quantity,T. Price,C. Price,Proceeds,Comm/Fee,Basis,Realized P/L,MTM P/L,Code
                Trades,Data,Order,Stocks,EUR,TST,"2024-01-02, 10:00:00",3,10,10,-30,-1,31,0,0,O
                Open Positions,Header,DataDiscriminator,Asset Category,Currency,Symbol,Quantity,Mult,Cost Price
                Open Positions,Data,Summary,Stocks,EUR,TST,3,1,10
                Dividends,Header,Currency,Date,Description,Amount
                Dividends,Data,EUR,2024-02-02,TST(ISIN) Cash Dividend EUR 0.1 per Share (Ordinary Dividend),0.3
                Financial Instrument Information,Header,Asset Category,Symbol,Description,Conid,Security ID,Type
                Financial Instrument Information,Data,Stocks,TST,TEST COMPANY,1,ISIN,COMMON
                """).replace("ISIN", share).getBytes(StandardCharsets.UTF_8);
        ImportBatchResponseDTO first = importFile(BrokerFormat.INTERACTIVE_BROKERS_STANDARD, "ib.csv", interactiveBrokers);
        assertThat(counts(first)).containsExactly(2, 0, 0, 0);
        assertThat(first.getMismatchCount()).isZero();
        assertThat(counts(importFile(BrokerFormat.INTERACTIVE_BROKERS_STANDARD, "ib.csv", interactiveBrokers))).containsExactly(0, 2, 0, 0);

        ImportBatchResponseDTO degiro = importFile(BrokerFormat.DEGIRO_STANDARD, "Account.csv", ("""
                Data,Czas,Data,Produkt,Isin,Opis,Kurs,Zmiana,,Saldo,,Identyfikator zlecenia
                05-03-2024,09:05,05-03-2024,TEST CO,ISIN,"Kupno 2 Test Co@12 EUR (ISIN)",,EUR,"-24,00",EUR,"0,00",a
                05-03-2024,09:05,05-03-2024,TEST CO,ISIN,DEGIRO Opłata Transakcyjna i/lub opłata stron trzecich,,EUR,"-1,00",EUR,"0,00",a
                """).replace("ISIN", share).getBytes(StandardCharsets.UTF_8));
        assertThat(counts(degiro)).containsExactly(2, 0, 0, 0);
        assertThat(transactions()).extracting(InvestmentTransactionResponseDTO::getInstrumentId).containsOnly(transactions().getFirst().getInstrumentId());
        assertThat(jdbcTemplate.queryForObject("SELECT sum(remaining) FROM lots WHERE account_id = ?", java.math.BigDecimal.class, accountId))
                .isEqualByComparingTo("5");
    }

    @Test
    void import_findsBossasShareByItsName_whenTheMoneyHasNoIsin() {
        String name = "T" + Math.abs(UUID.randomUUID().getMostSignificantBits() % 100_000_000L);
        ImportBatchResponseDTO trades = importFile(BrokerFormat.BOSSA_STANDARD, "hisPW.csv", ("""
                data;papier;isin;-;ilość;cena;wartość;prowizja;po prowizji;waluta
                02.01.2024 10:00:00;%s;%s;K;10;15,00;150,00;5,00;155,00;PLN
                """).formatted(name, isin).getBytes(java.nio.charset.Charset.forName("windows-1250")));
        assertThat(counts(trades)).containsExactly(1, 0, 0, 0);

        ImportBatchResponseDTO money = importFile(BrokerFormat.BOSSA_STANDARD, "operacje.csv", ("""
                data;tytuł operacji;szczegóły;kwota;waluta
                2024-01-01;Przelew do DM BOŚ;;200,00;PLN
                2024-02-01;Wypłata dywidendy %s;;10,00;PLN
                """).formatted(name).getBytes(StandardCharsets.UTF_8));
        assertThat(counts(money)).containsExactly(2, 0, 0, 0);
        assertThat(transactions()).filteredOn(each -> each.getInstrumentId() != null)
                .extracting(InvestmentTransactionResponseDTO::getInstrumentId).hasSize(2)
                .containsOnly(transactions().stream().filter(each -> "BUY".equals(each.getTransactionType())).findFirst().orElseThrow().getInstrumentId());
    }

    private ImportBatchResponseDTO importCsv(String rows) {
        return importFile(HEADER + rows);
    }

    private ImportBatchResponseDTO importFile(String content) {
        return importFile(BrokerFormat.TRADING212_STANDARD, "t212.csv", content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void import_readsAnyBrokersFile_byItsMatchedColumns() {
        String share = "Zmyślona " + UUID.randomUUID();
        String trades = """
                Dzień;Co;Papier;Sztuk;Cena;Uwagi
                05.01.2024;Zakup;%s;10;5,00;x
                06.01.2024;Zbyto;%s;4;6,00;y
                """.formatted(share, share);
        String match = """
                {"sheet":0,"headerRow":1,"columns":{"0":"DATE","1":"KIND","2":"NAME","3":"QUANTITY","4":"PRICE"},"words":{"Zbyto":"SELL"}}""";
        assertThat(counts(importMatched(trades, match))).containsExactly(2, 0, 0, 0);
        assertThat(accountRepository.findById(accountId).orElseThrow().hasOnlyTrades()).isTrue();
        assertThat(holdingService.getAllHoldingsForAccount(accountId, userId)).extracting(HoldingResponseDTO::getQuantity)
                .allSatisfy(quantity -> assertThat(new BigDecimal(quantity)).isEqualByComparingTo("6"));

        //The next file is matched the same way by itself, and brings only what's new
        var preview = importMatchService.preview(userId, accountId, trades.getBytes(StandardCharsets.UTF_8), null);
        assertThat(preview.file().remembered()).isTrue();
        assertThat(preview.count()).isEqualTo(2);
        assertThat(preview.onlyTrades()).isTrue();
        ImportBatchResponseDTO again = importMatched(trades + "07.01.2024;Zakup;" + share + ";1;7,00;\n", null);
        assertThat(counts(again)).containsExactly(1, 2, 0, 0);

        //With a deposit in a later file, the money is known too
        ImportBatchResponseDTO deposit = importMatched("Date,Type,Amount\n2024-01-01,Deposit,500.00\n", null);
        assertThat(accountRepository.findById(accountId).orElseThrow().hasOnlyTrades()).isFalse();
        importBatchService.cancelBatch(UUID.fromString(deposit.getId()), accountId, userId);
        assertThat(accountRepository.findById(accountId).orElseThrow().hasOnlyTrades()).isTrue();
    }

    private ImportBatchResponseDTO importMatched(String content, String match) {
        return importFile(BrokerFormat.OTHER, "other.csv", content.getBytes(StandardCharsets.UTF_8), match);
    }

    private ImportBatchResponseDTO importFile(BrokerFormat format, String name, byte[] bytes) {
        return importFile(format, name, bytes, null);
    }

    private ImportBatchResponseDTO importFile(BrokerFormat format, String name, byte[] bytes, String match) {
        when(fileStorageService.uploadFile(any(), any(), any())).thenReturn("key");
        when(fileStorageService.downloadFile("key")).thenReturn(new ByteArrayInputStream(bytes));

        UUID batchId = UUID.fromString(importService.initiateImport(userId, accountId,
                format, new MockMultipartFile("file", name, "application/octet-stream", bytes), match).getId());

        return await().atMost(Duration.ofSeconds(20)).until(
                () -> importBatchService.getBatchById(batchId, accountId, userId),
                batch -> batch.getFinishedAt() != null);
    }
}

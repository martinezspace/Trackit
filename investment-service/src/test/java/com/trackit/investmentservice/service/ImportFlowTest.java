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

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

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
                        + "Currency conversion,2024-01-03 10:00:00,,,,,C1,,,,,5.00,EUR\n");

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
        assertThat(issues.get(0).getReason()).contains("Currency conversion");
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
                new MockMultipartFile("file", "t212.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8))).getId());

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

    private List<Integer> counts(ImportBatchResponseDTO batch) {
        return List.of(batch.getNewCount(), batch.getDuplicateCount(), batch.getSkippedCount(), batch.getFailedCount());
    }

    private List<InvestmentTransactionResponseDTO> transactions() {
        return inTransaction.execute(status -> transactionRepository
                .findByAccount_IdAndCancelledAtIsNull(accountId).stream()
                .map(transactionMapper::toResponseDTO)
                .toList());
    }

    private ImportBatchResponseDTO importCsv(String rows) {
        return importFile(HEADER + rows);
    }

    private ImportBatchResponseDTO importFile(String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        when(fileStorageService.uploadFile(any(), any(), any())).thenReturn("key");
        when(fileStorageService.downloadFile("key")).thenReturn(new ByteArrayInputStream(bytes));

        UUID batchId = UUID.fromString(importService.initiateImport(userId, accountId,
                BrokerFormat.TRADING212_STANDARD, new MockMultipartFile("file", "t212.csv", "text/csv", bytes)).getId());

        return await().atMost(Duration.ofSeconds(20)).until(
                () -> importBatchService.getBatchById(batchId, accountId, userId),
                batch -> batch.getFinishedAt() != null);
    }
}

package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.ImportBatchResponseDTO;
import com.trackit.investmentservice.dto.ImportIssueResponseDTO;
import com.trackit.investmentservice.dto.InvestmentTransactionResponseDTO;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

//A whole import against a real database: file in, transactions and holdings out
@SpringBootTest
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

    @MockitoBean
    private FileStorageService fileStorageService;

    private final UUID userId = UUID.randomUUID();
    private UUID accountId;
    //Instruments are shared between users, so each test uses its own
    private String isin;

    @BeforeEach
    void setUp() {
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
    void import_savesRowsAgain_afterTheyWereCancelled() {
        ImportBatchResponseDTO first = importCsv(buy("B1"));
        List<InvestmentTransaction> saved = transactionRepository.findByBatch_Id(UUID.fromString(first.getId()));
        saved.forEach(t -> t.setCancelledAt(Instant.now()));
        transactionRepository.saveAll(saved);

        ImportBatchResponseDTO second = importCsv(buy("B1"));

        assertThat(counts(second)).containsExactly(1, 0, 0, 0);
        assertThat(transactions()).hasSize(1);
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

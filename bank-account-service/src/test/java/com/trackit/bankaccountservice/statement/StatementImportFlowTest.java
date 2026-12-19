package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.dto.StatementImportResponseDTO;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static com.trackit.bankaccountservice.statement.ErsteStatements.*;
import static org.assertj.core.api.Assertions.assertThat;

//Imports really commit, so this class has its own database
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:tc:postgresql:16-alpine:///statements?TC_TMPFS=/var/lib/postgresql/data:rw",
        "spring.task.scheduling.enabled=false"
})
class StatementImportFlowTest {

    @Autowired
    private StatementImportService importService;
    @Autowired
    private BankAccountRepository accountRepository;
    @Autowired
    private TransactionRepository transactionRepository;

    @Test
    void importStatement_createsTheAccount_andSavesEveryRow() {
        UUID userId = UUID.randomUUID();

        StatementImportResponseDTO result = importFile(userId, THREE_ROWS);

        assertThat(result.getStatus()).isEqualTo("COMPLETED");
        assertThat(result.getNewCount()).isEqualTo(3);
        assertThat(result.getDuplicateCount()).isZero();
        assertThat(result.getMismatchCount()).isZero();
        BankAccount account = accountRepository.findByUserIdAndIban(userId, "PL" + NUMBER).orElseThrow();
        assertThat(result.getAccountId()).isEqualTo(account.getId().toString());
        assertThat(account.getConnection()).isNull();
        assertThat(account.getCurrency()).isEqualTo("PLN");
        assertThat(account.getName()).isEqualTo("Erste PLN ··2874");
        assertThat(account.getCurrentBalance()).isEqualByComparingTo("1150");

        List<Transaction> saved = transactions(account);
        assertThat(saved).extracting(Transaction::getAmount, Transaction::getDirection)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(new BigDecimal("1000.00"), TransactionDirection.INBOUND),
                        org.assertj.core.groups.Tuple.tuple(new BigDecimal("50.00"), TransactionDirection.OUTBOUND),
                        org.assertj.core.groups.Tuple.tuple(new BigDecimal("200.00"), TransactionDirection.INBOUND));
        assertThat(saved).allSatisfy(transaction -> {
            assertThat(transaction.isManual()).isFalse();
            assertThat(transaction.getBatch()).isNotNull();
        });
    }

    @Test
    void importStatement_skipsWhatTheAccountHas_whenAnOverlappingFileComesLater() {
        UUID userId = UUID.randomUUID();
        importFile(userId, THREE_ROWS);

        //A newer export: one new row on top, and the old rows numbered differently
        StatementImportResponseDTO result = importFile(userId, ACCOUNT
                + "06-02-2026,06-02-2026,Zakup BLIK,,,\"-10,00\",\"1 140,00\",1,\n"
                + THREE_ROWS.substring(ACCOUNT.length()).replace(",1,\n", ",9,\n"));

        assertThat(result.getNewCount()).isEqualTo(1);
        assertThat(result.getDuplicateCount()).isEqualTo(3);
        BankAccount account = accountRepository.findByUserIdAndIban(userId, "PL" + NUMBER).orElseThrow();
        assertThat(transactions(account)).hasSize(4);
        assertThat(account.getCurrentBalance()).isEqualByComparingTo("1140");
    }

    @Test
    void importStatement_keepsTwoRowsAlikeInEverything_asTwoTransactions() {
        UUID userId = UUID.randomUUID();
        String twice = ACCOUNT
                + "02-01-2026,02-01-2026,Wpłata,,,\"5,00\",\"5,00\",1,\n"
                + "02-01-2026,02-01-2026,Wpłata,,,\"5,00\",\"5,00\",2,\n";

        assertThat(importFile(userId, twice).getNewCount()).isEqualTo(2);
        assertThat(importFile(userId, twice).getDuplicateCount()).isEqualTo(2);
    }

    @Test
    void importStatement_listsRowsWhoseBalanceDoesntFollow() {
        UUID userId = UUID.randomUUID();
        StatementImportResponseDTO result = importFile(userId, ACCOUNT
                + "07-02-2026,07-02-2026,Przelew,,,\"-100,00\",\"800,00\",1,\n"
                + "06-02-2026,06-02-2026,Przelew,,,\"-20,00\",\"900,00\",2,\n"
                + "05-02-2026,05-02-2026,Przelew,,,\"-50,00\",\"950,00\",3,\n"
                + "02-01-2026,02-01-2026,Wpłata,,,\"1 000,00\",\"1 000,00\",4,\n");

        assertThat(result.getMismatchCount()).isEqualTo(1);
        assertThat(importService.getIssues(userId, UUID.fromString(result.getId())))
                .extracting(issue -> issue.getRowNumber() + " " + issue.getKind())
                .containsExactly("3 MISMATCH");
    }

    @Test
    void importStatement_marksACardAccount_andLeavesItsBalanceUnknown() {
        UUID userId = UUID.randomUUID();
        StatementImportResponseDTO result = importFile(userId, ACCOUNT
                + "07-02-2026,05-02-2026,DOP. VISA SKLEP,,,\"-10,00\",\"5 000,00\",1,\n"
                + "06-02-2026,04-02-2026,DOP. VISA SKLEP,,,\"-20,00\",\"5 000,00\",2,\n"
                + "05-02-2026,03-02-2026,DOP. VISA SKLEP,,,\"-30,00\",\"5 000,00\",3,\n");

        assertThat(result.getNewCount()).isEqualTo(3);
        assertThat(result.getMismatchCount()).isNull();
        BankAccount account = accountRepository.findByUserIdAndIban(userId, "PL" + NUMBER).orElseThrow();
        assertThat(account.getAccountType()).isEqualTo(com.trackit.bankaccountservice.model.AccountType.CREDIT);
        assertThat(account.getCurrentBalance()).isNull();
        assertThat(transactions(account)).allSatisfy(transaction -> assertThat(transaction.getBalanceAfter()).isNull());
    }

    @Test
    void importStatement_failsWithAReason_whenTheFileIsntAStatement() {
        UUID userId = UUID.randomUUID();

        StatementImportResponseDTO result = importFile(userId, "hello,world\n");

        assertThat(result.getStatus()).isEqualTo("FAILED");
        assertThat(result.getAccountId()).isNull();
        assertThat(result.getFailureReason()).isEqualTo("This isn't an Erste statement: its first line doesn't name an account");
        assertThat(importService.getImports(userId, null)).hasSize(1);
    }

    @Test
    void importStatement_fails_whenTheAccountWithThatNumberHasAnotherCurrency() {
        UUID userId = UUID.randomUUID();
        importFile(userId, THREE_ROWS);

        StatementImportResponseDTO result = importFile(userId, THREE_ROWS.replace(",PLN,", ",EUR,"));

        assertThat(result.getStatus()).isEqualTo("FAILED");
        assertThat(result.getFailureReason()).contains("another currency");
    }

    @Test
    void getImports_listsOnlyTheUsersOwn() {
        UUID userId = UUID.randomUUID();
        importFile(userId, THREE_ROWS);
        importFile(UUID.randomUUID(), THREE_ROWS);

        assertThat(importService.getImports(userId, null)).hasSize(1);
    }

    private StatementImportResponseDTO importFile(UUID userId, String content) {
        return importService.importStatement(userId, StatementFormat.ERSTE_CSV, "historia.csv",
                new ByteArrayInputStream(bytes(content)));
    }

    private List<Transaction> transactions(BankAccount account) {
        return transactionRepository.findAll().stream()
                .filter(transaction -> transaction.getAccount().getId().equals(account.getId()))
                .sorted(Comparator.comparing(Transaction::getBookingDate))
                .toList();
    }
}

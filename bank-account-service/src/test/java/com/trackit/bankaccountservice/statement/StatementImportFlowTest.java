package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.dto.StatementImportResponseDTO;
import com.trackit.bankaccountservice.dto.StatementUploadResponseDTO;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static com.trackit.bankaccountservice.statement.ErsteStatements.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    void importStatement_savesFilesFromTheNewestBanks() {
        UUID userId = UUID.randomUUID();

        assertThat(List.of(OtherStatements.MILLENNIUM, OtherStatements.PEKAO, OtherStatements.ALIOR))
                .allSatisfy(file -> assertThat(importFile(userId, file).getStatus()).isEqualTo("COMPLETED"));
    }

    @Test
    void importStatement_savesNothing_whenTheBankIsUnknown() {
        UUID userId = UUID.randomUUID();

        var result = importService.importStatement(userId, "other.csv", "hello,world\n".getBytes(StandardCharsets.UTF_8), null, false);

        assertThat(result.unknownBank()).isTrue();
        assertThat(result.imports()).isEmpty();
        assertThat(importService.getImports(userId, null)).isEmpty();
    }

    private static final String OTHER_BANK = """
            Datum;Betrag;Zweck;Stand
            05.02.2026;-50,00;Laden;950,00
            04.02.2026;-50,00;Kiosk;1000,00
            03.02.2026;1050,00;Lohn;1050,00
            """;
    private static final String MATCH = """
            {"sheet":0,"headerRow":1,"columns":{"0":"DATE","1":"AMOUNT","2":"DESCRIPTION","3":"BALANCE"}}""";

    @Test
    void importMatched_readsAnyBanksFile_andRemembersItsColumns() {
        UUID userId = UUID.randomUUID();
        assertThat(importService.preview(userId, bytes(OTHER_BANK), null, null).file().missing()).containsExactly("DATE", "AMOUNT");

        StatementImportResponseDTO first = importService.importMatched(userId, "a.csv", bytes(OTHER_BANK), MATCH, null, " Sparkasse ", "EUR");

        assertThat(first.getNewCount()).isEqualTo(3);
        assertThat(first.getMismatchCount()).isZero();
        assertThat(first.getAccountName()).isEqualTo("Sparkasse");
        BankAccount account = accountRepository.findByIdAndUserId(UUID.fromString(first.getAccountId()), userId).orElseThrow();
        assertThat(account.getCurrency()).isEqualTo("EUR");
        assertThat(account.getCurrentBalance()).isEqualByComparingTo("950");

        String later = OTHER_BANK.replace("Stand\n", "Stand\n05.02.2026;-50,00;Laden;900,00\n");
        var preview = importService.preview(userId, bytes(later), account.getId(), null);
        assertThat(preview.file().remembered()).isTrue();
        assertThat(preview.count()).isEqualTo(4);
        assertThat(preview.currency()).isEqualTo("EUR");
        assertThat(preview.rows().getFirst().date()).isEqualTo("2026-02-05");

        //Matched in another way, it's still the same payments. The third 50 is one more.
        String withoutText = MATCH.replace(",\"2\":\"DESCRIPTION\"", "");
        StatementImportResponseDTO second = importService.importMatched(userId, "b.csv", bytes(later), withoutText, account.getId(), null, null);
        assertThat(second.getNewCount()).isEqualTo(1);
        assertThat(second.getDuplicateCount()).isEqualTo(3);
        assertThat(importService.importMatched(userId, "b.csv", bytes(later), MATCH, account.getId(), null, null).getNewCount()).isZero();
        assertThat(transactions(account)).hasSize(4);
    }

    @Test
    void importMatched_refusesWhatItCantUse() {
        UUID userId = UUID.randomUUID();
        assertThatThrownBy(() -> importService.importMatched(userId, "a.csv", bytes(OTHER_BANK), "{}", null, "Bank", "EUR"))
                .hasMessage("Not every column that's needed is matched");
        assertThatThrownBy(() -> importService.importMatched(userId, "a.csv", bytes(OTHER_BANK), MATCH, null, " ", "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> importService.importMatched(userId, "a.csv", bytes(OTHER_BANK), MATCH, null, "Bank", "euro"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> importService.importMatched(userId, "a.csv", bytes(OTHER_BANK), MATCH, UUID.randomUUID(), null, null))
                .isInstanceOf(com.trackit.bankaccountservice.exception.ResourceNotFoundException.class);
        assertThat(importService.getImports(userId, null)).isEmpty();
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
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
        return upload(userId, content, null, false).imports().getFirst();
    }

    @Test
    void importStatement_fillsEveryAccountInTheFile() {
        UUID userId = UUID.randomUUID();

        StatementUploadResponseDTO result = upload(userId, OtherStatements.MBANK_LIST, null, false);

        assertThat(result.imports()).extracting(StatementImportResponseDTO::getAccountName, StatementImportResponseDTO::getNewCount,
                        StatementImportResponseDTO::getPendingCount)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("mBank PLN ··5387", 3, 1),
                        org.assertj.core.groups.Tuple.tuple("mBank EUR ··9999", 1, 0));
        assertThat(upload(userId, OtherStatements.MBANK_LIST, null, false).imports())
                .extracting(StatementImportResponseDTO::getNewCount).containsExactly(0, 0);
        assertThat(accountRepository.findByUserId(userId)).hasSize(2)
                .allSatisfy(account -> assertThat(account.getCurrentBalance()).isNull());
    }

    @Test
    void importStatement_findsARevolutAccountAgain_byItsProductAndCurrency() {
        UUID userId = UUID.randomUUID();
        upload(userId, OtherStatements.REVOLUT, null, false);

        StatementUploadResponseDTO later = upload(userId, OtherStatements.REVOLUT.substring(0, OtherStatements.REVOLUT.indexOf('\n') + 1)
                + "CARD_PAYMENT,Current,2026-12-06 12:00:00,2026-12-07 12:00:00,Sklep Testowy,-3.00,0.00,PLN,COMPLETED,67.00\n", null, false);

        assertThat(later.whichAccount()).isEmpty();
        assertThat(accountRepository.findByUserId(userId)).extracting(BankAccount::getName)
                .containsExactlyInAnyOrder("Revolut PLN", "Revolut Savings PLN");
        assertThat(later.imports().getFirst().getAccountName()).isEqualTo("Revolut PLN");
    }

    @Test
    void importStatement_asksWhichAccount_onlyWhenAPkoFileFitsNoneForCertain() {
        UUID userId = UUID.randomUUID();
        String first = OtherStatements.PKO;
        String header = first.substring(0, first.indexOf('\n') + 1);
        String later = header + "\"2026-12-09\",\"2026-12-09\",\"Przelew z rachunku\",\"-6.80\",\"PLN\",\"+1900.00\",\"Tytuł : KINO\"\n";
        String accountId = upload(userId, first, null, false).imports().getFirst().getAccountId();

        //It overlaps, so it's the same account
        assertThat(upload(userId, first, null, false).imports().getFirst().getAccountId()).isEqualTo(accountId);

        StatementUploadResponseDTO asked = upload(userId, later, null, false);
        assertThat(asked.imports()).isEmpty();
        assertThat(asked.whichAccount()).containsExactly(new StatementUploadResponseDTO.AccountChoiceResponseDTO(accountId, "PKO PLN"));
        assertThat(importService.getImports(userId, null)).hasSize(2);

        assertThat(upload(userId, later, UUID.fromString(accountId), false).imports().getFirst().getAccountId()).isEqualTo(accountId);
        assertThat(upload(userId, later.replace("KINO", "TEATR"), null, true).imports().getFirst().getAccountId()).isNotEqualTo(accountId);
        assertThat(accountRepository.findByUserId(userId)).hasSize(2);
    }

    @Test
    void importStatement_refusesAnotherUsersAccount() {
        UUID stranger = UUID.randomUUID();
        String theirs = upload(stranger, OtherStatements.PKO, null, false).imports().getFirst().getAccountId();
        UUID userId = UUID.randomUUID();

        StatementImportResponseDTO result = upload(userId, OtherStatements.PKO, UUID.fromString(theirs), false).imports().getFirst();

        assertThat(result.getFailureReason()).isEqualTo("This file doesn't fit the chosen account");
        assertThat(accountRepository.findByUserId(userId)).isEmpty();
    }

    private StatementUploadResponseDTO upload(UUID userId, String content, UUID accountId, boolean newAccount) {
        return importService.importStatement(userId, "historia.csv", bytes(content), accountId, newAccount);
    }

    private List<Transaction> transactions(BankAccount account) {
        return transactionRepository.findAll().stream()
                .filter(transaction -> transaction.getAccount().getId().equals(account.getId()))
                .sorted(Comparator.comparing(Transaction::getBookingDate))
                .toList();
    }
}

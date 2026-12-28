package com.trackit.bankaccountservice.connection;

import com.trackit.bankaccountservice.connection.BankDataProvider.Account;
import com.trackit.bankaccountservice.connection.BankDataProvider.Balance;
import com.trackit.bankaccountservice.connection.BankDataProvider.Bank;
import com.trackit.bankaccountservice.connection.BankDataProvider.BankTransactionData;
import com.trackit.bankaccountservice.connection.BankDataProvider.Session;
import com.trackit.bankaccountservice.dto.BankConnectionResponseDTO;
import com.trackit.bankaccountservice.dto.ConnectResponseDTO;
import com.trackit.bankaccountservice.dto.StatementImportResponseDTO;
import com.trackit.bankaccountservice.model.AccountType;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.BankConnection;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.AuthStateRepository;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.BankConnectionRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.statement.StatementImportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

//Connections really commit, so this class has its own database
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:tc:postgresql:16-alpine:///connections?TC_TMPFS=/var/lib/postgresql/data:rw",
        "spring.task.scheduling.enabled=false"
})
class BankConnectionFlowTest {

    private static final Bank MOCK = new Bank("Mock ASPSP", "PL", null, Duration.ofDays(180));
    private static final String IBAN = "PL11109010140000071219812874";

    @MockitoBean
    private BankDataProvider provider;
    @Autowired
    private BankConnectionService connections;
    @Autowired
    private BankSyncService syncService;
    @Autowired
    private StatementImportService statements;
    @Autowired
    private BankConnectionRepository connectionRepository;
    @Autowired
    private AuthStateRepository stateRepository;
    @Autowired
    private BankAccountRepository accountRepository;
    @Autowired
    private TransactionRepository transactionRepository;
    @Autowired
    private SessionCipher cipher;
    @Autowired
    private org.springframework.transaction.PlatformTransactionManager transactionManager;

    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        when(provider.banks("PL")).thenReturn(List.of(MOCK));
        when(provider.start(eq(MOCK), anyString(), any())).thenReturn("https://bank.example/login");
        when(provider.balance(anyString())).thenReturn(Optional.empty());
    }

    @Test
    void start_sendsARandomOneTimeState_andTheConsentTheBankAllows() {
        ConnectResponseDTO started = connections.start(userId, "Mock ASPSP", "PL");

        assertThat(started.getUrl()).isEqualTo("https://bank.example/login");
        ArgumentCaptor<String> state = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Instant> until = ArgumentCaptor.forClass(Instant.class);
        verify(provider).start(eq(MOCK), state.capture(), until.capture());
        assertThat(state.getValue()).hasSizeGreaterThanOrEqualTo(40).isNotEqualTo(started.getConnectionId());
        assertThat(until.getValue()).isBetween(Instant.now().plus(Duration.ofDays(179)), Instant.now().plus(Duration.ofDays(180)));
        //Not listed until the user approves
        assertThat(connections.connections(userId)).isEmpty();
    }

    @Test
    void start_refusesABankTheProviderDoesntOffer() {
        assertThatThrownBy(() -> connections.start(userId, "Some Other Bank", "PL"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void whenItsNotOpenToEveryone_onlyWhoHasAConnectionCanMakeAnother() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", IBAN, "Konto osobiste", "JAN TESTOWY", "PLN", AccountType.CURRENT));
        connections.finish(userId, state, "code-1", null);
        UUID stranger = UUID.randomUUID();
        connections.start(stranger, "Mock ASPSP", "PL"); //Never finished, so it doesn't count

        BankConnectionService closed = new BankConnectionService(provider, connectionRepository, stateRepository, accountRepository,
                syncService, cipher, new org.springframework.transaction.support.TransactionTemplate(transactionManager), java.time.Clock.systemUTC(),
                new EnableBankingProperties("http://x", "app", "/key.pem", "", "http://x", 6, false));

        assertThat(closed.banks(userId, "PL")).hasSize(1);
        assertThatThrownBy(() -> closed.banks(stranger, "PL")).isInstanceOf(ConnectingNotOpenException.class);
        assertThatThrownBy(() -> closed.start(stranger, "Mock ASPSP", "PL")).isInstanceOf(ConnectingNotOpenException.class);
    }

    @Test
    void finish_savesTheSessionEncrypted_bringsInTheAccounts_andSyncsTheirWholeHistory() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", IBAN, "Konto osobiste", "JAN TESTOWY", "PLN", AccountType.CURRENT),
                new Account("u-2", null, "Karta", "JAN TESTOWY", "PLN", AccountType.CREDIT));
        when(provider.transactions("u-1", null)).thenReturn(List.of(
                transaction("eb:1", "2026-12-01", "100.00", TransactionDirection.INBOUND),
                transaction("eb:2", "2026-12-02", "20.00", TransactionDirection.OUTBOUND)));
        when(provider.transactions("u-2", null)).thenReturn(List.of());
        when(provider.balance("u-1")).thenReturn(Optional.of(new Balance(new BigDecimal("80.00"), LocalDate.of(2026, 12, 2))));

        BankConnectionResponseDTO connected = connections.finish(userId, state, "code-1", null);

        assertThat(connected.getStatus()).isEqualTo("ACTIVE");
        assertThat(connected.getLastSyncedAt()).isNotNull();
        assertThat(connected.getLastError()).isNull();
        assertThat(connected.getConsentExpiresAt()).startsWith("2027-06-17");
        BankConnection saved = connectionRepository.findById(UUID.fromString(connected.getId())).orElseThrow();
        assertThat(saved.getEncryptedSession()).isNotEqualTo("session-1");
        assertThat(cipher.decrypt(saved.getEncryptedSession())).isEqualTo("session-1");

        List<BankAccount> accounts = accountRepository.findByConnectionId(saved.getId());
        assertThat(accounts).extracting(BankAccount::getName, BankAccount::getAccountType)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("Konto osobiste ··2874", AccountType.CURRENT),
                        org.assertj.core.groups.Tuple.tuple("Karta", AccountType.CREDIT));
        BankAccount current = accounts.stream().filter(each -> IBAN.equals(each.getIban())).findFirst().orElseThrow();
        assertThat(current.getOwnerName()).isEqualTo("JAN TESTOWY");
        assertThat(current.getCurrentBalance()).isEqualByComparingTo("80");
        assertThat(transactionsOf(current)).extracting(Transaction::getExternalId).containsExactly("eb:1", "eb:2");
        assertThat(connections.connections(userId)).hasSize(1);
    }

    @Test
    void finish_isRefused_forAnotherUser_orTwice_andAStateIsUsedOnlyOnce() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", null, "Konto", "JAN TESTOWY", "PLN", AccountType.CURRENT));
        when(provider.transactions("u-1", null)).thenReturn(List.of());

        assertThatThrownBy(() -> connections.finish(UUID.randomUUID(), state, "code-1", null))
                .hasMessage("This answer from the bank doesn't belong to a connection you started");
        connections.finish(userId, state, "code-1", null);
        assertThatThrownBy(() -> connections.finish(userId, state, "code-1", null))
                .hasMessage("This answer from the bank was already used");
    }

    @Test
    void finish_withoutApproval_forgetsTheConnection() {
        String state = startAndGetState();

        assertThatThrownBy(() -> connections.finish(userId, state, null, "access_denied"))
                .hasMessage("The bank didn't give access, so nothing was connected");
        assertThat(connectionRepository.findByUserId(userId)).isEmpty();
        assertThat(stateRepository.findById(state)).isEmpty();
        verify(provider, never()).finish(any());
    }

    @Test
    void finish_withoutAnyAccounts_endsTheSession_andForgetsTheConnection() {
        String state = startAndGetState();
        approvedWith();

        assertThatThrownBy(() -> connections.finish(userId, state, "code-1", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("didn't share any accounts");

        assertThat(connectionRepository.findAll()).noneMatch(each -> each.getUserId().equals(userId));
        verify(provider).end("session-1");
    }

    @Test
    void anAccountFromStatementFiles_isCarriedOn_andWhatTheFilesHadIsntAddedTwice() {
        statements.importStatement(userId, "historia.csv", ("""
                2026-12-10,01-12-2026,'11 1090 1014 0000 0712 1981 2874,JAN TESTOWY,PLN,"80,00","80,00",2,
                02-12-2026,02-12-2026,Zakup,,,"-20,00","80,00",1,
                01-12-2026,01-12-2026,Wpłata,,,"100,00","100,00",2,
                """).getBytes(StandardCharsets.UTF_8), null, false);
        BankAccount fromFiles = accountRepository.findByUserIdAndIban(userId, IBAN).orElseThrow();

        String state = startAndGetState();
        approvedWith(new Account("u-1", IBAN, "Konto osobiste", "JAN TESTOWY", "PLN", AccountType.CURRENT));
        when(provider.transactions("u-1", null)).thenReturn(List.of(
                transaction("eb:1", "2026-12-01", "100.00", TransactionDirection.INBOUND),
                transaction("eb:2", "2026-12-02", "20.00", TransactionDirection.OUTBOUND),
                transaction("eb:3", "2026-12-03", "7.00", TransactionDirection.OUTBOUND)));
        connections.finish(userId, state, "code-1", null);

        BankAccount carriedOn = accountRepository.findById(fromFiles.getId()).orElseThrow();
        assertThat(carriedOn.getConnection()).isNotNull();
        assertThat(carriedOn.getExternalAccountId()).isEqualTo("u-1");
        assertThat(accountRepository.findByUserIdAndActiveTrue(userId)).hasSize(1);
        assertThat(transactionsOf(carriedOn)).hasSize(3)
                .filteredOn(each -> each.getExternalId().startsWith("eb:")).extracting(Transaction::getExternalId)
                .containsExactly("eb:3");
    }

    //Some banks give only whose account it is
    @Test
    void anAccountWithoutItsOwnName_isNamedAfterItsBankCurrencyAndNumber() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", IBAN, null, "JAN TESTOWY", "PLN", AccountType.CURRENT));

        connections.finish(userId, state, "code-1", null);

        assertThat(accountRepository.findByUserIdAndIban(userId, IBAN).orElseThrow().getName()).isEqualTo("Mock ASPSP PLN ··2874");
    }

    //Banks give a shorter history than files, so older files often come after connecting
    @Test
    void aFileImportedAfterConnecting_addsOnlyWhatTheBankDidntGive() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", IBAN, "Konto osobiste", "JAN TESTOWY", "PLN", AccountType.CURRENT));
        when(provider.transactions("u-1", null)).thenReturn(List.of(
                transaction("eb:1", "2026-12-02", "20.00", TransactionDirection.OUTBOUND),
                transaction("eb:2", "2026-12-03", "7.00", TransactionDirection.OUTBOUND)));
        connections.finish(userId, state, "code-1", null);
        //The second 20.00 of 2 December is another payment, which the bank didn't give
        byte[] file = """
                2026-12-10,01-12-2026,'11 1090 1014 0000 0712 1981 2874,JAN TESTOWY,PLN,"53,00","53,00",4,
                03-12-2026,03-12-2026,Bilet,,,"-7,00","53,00",1,
                02-12-2026,02-12-2026,Zakup,,,"-20,00","60,00",2,
                02-12-2026,02-12-2026,Zakup,,,"-20,00","80,00",3,
                01-12-2026,01-12-2026,Wpłata,,,"100,00","100,00",4,
                """.getBytes(StandardCharsets.UTF_8);

        StatementImportResponseDTO first = statements.importStatement(userId, "a.csv", file, null, false).imports().getFirst();
        StatementImportResponseDTO again = statements.importStatement(userId, "a.csv", file, null, false).imports().getFirst();

        assertThat(List.of(first.getNewCount(), first.getDuplicateCount())).containsExactly(2, 2);
        assertThat(List.of(again.getNewCount(), again.getDuplicateCount())).containsExactly(0, 4);
        BankAccount account = accountRepository.findByUserIdAndIban(userId, IBAN).orElseThrow();
        assertThat(transactionsOf(account)).extracting(each -> each.getAmount().intValue()).containsExactlyInAnyOrder(100, 20, 20, 7);
    }

    @Test
    void aLaterSync_goesBackAFewDays_andAddsOnlyWhatsNew() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", null, "Konto", "JAN TESTOWY", "PLN", AccountType.CURRENT));
        when(provider.transactions("u-1", null)).thenReturn(List.of(transaction("eb:1", "2026-12-01", "5.00", TransactionDirection.OUTBOUND)));
        UUID id = UUID.fromString(connections.finish(userId, state, "code-1", null).getId());

        when(provider.transactions(eq("u-1"), any(LocalDate.class))).thenReturn(List.of(
                transaction("eb:1", "2026-12-01", "5.00", TransactionDirection.OUTBOUND),
                transaction("eb:2", "2026-12-05", "6.00", TransactionDirection.OUTBOUND)));
        connections.sync(userId, id);

        ArgumentCaptor<LocalDate> from = ArgumentCaptor.forClass(LocalDate.class);
        verify(provider, org.mockito.Mockito.times(2)).transactions(eq("u-1"), from.capture());
        assertThat(from.getAllValues()).containsExactly(null, LocalDate.now().minusDays(5));
        assertThat(transactionsOf(accountRepository.findByConnectionId(id).getFirst()))
                .extracting(Transaction::getExternalId).containsExactly("eb:1", "eb:2");
    }

    @Test
    void anEndedConsent_endsTheConnection_butKeepsItsHistory() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", null, "Konto", "JAN TESTOWY", "PLN", AccountType.CURRENT));
        when(provider.transactions("u-1", null)).thenReturn(List.of(transaction("eb:1", "2026-12-01", "5.00", TransactionDirection.OUTBOUND)));
        UUID id = UUID.fromString(connections.finish(userId, state, "code-1", null).getId());

        when(provider.transactions(eq("u-1"), any(LocalDate.class)))
                .thenThrow(new ProviderException("The bank's consent has ended. Connect the bank again.", true));
        BankConnectionResponseDTO synced = connections.sync(userId, id);

        assertThat(synced.getStatus()).isEqualTo("EXPIRED");
        assertThat(synced.getLastError()).isEqualTo("The bank's consent has ended. Connect the bank again.");
        assertThat(transactionsOf(accountRepository.findByConnectionId(id).getFirst())).hasSize(1);
        assertThatThrownBy(() -> connections.sync(userId, id)).isInstanceOf(IllegalArgumentException.class);
    }

    //Before the old consent ends, as a reminder asks for
    @Test
    void renewingAccess_carriesOnTheSameAccounts_andEndsTheOldSession() {
        Account current = new Account("u-1", IBAN, "Konto osobiste", "JAN TESTOWY", "PLN", AccountType.CURRENT);
        Account card = new Account("u-2", null, "Karta", "JAN TESTOWY", "PLN", AccountType.CREDIT);
        String first = startAndGetState();
        approvedWith(current, card);
        when(provider.transactions("u-1", null)).thenReturn(List.of(transaction("eb:1", "2026-12-01", "5.00", TransactionDirection.OUTBOUND)));
        UUID old = UUID.fromString(connections.finish(userId, first, "code-1", null).getId());
        BankAccount closed = accountRepository.findByConnectionId(old).stream().filter(each -> each.getIban() == null).findFirst().orElseThrow();
        closed.setActive(false);
        accountRepository.save(closed);

        when(provider.start(eq(MOCK), anyString(), any())).thenReturn("https://bank.example/login");
        connections.start(userId, "Mock ASPSP", "PL");
        ArgumentCaptor<String> states = ArgumentCaptor.forClass(String.class);
        verify(provider, org.mockito.Mockito.atLeastOnce()).start(eq(MOCK), states.capture(), any());
        when(provider.finish("code-2")).thenReturn(new Session("session-2", Instant.parse("2027-12-01T10:00:00Z"), List.of(
                new Account("v-1", IBAN, "Konto osobiste", "JAN TESTOWY", "PLN", AccountType.CURRENT),
                new Account("v-2", null, "Karta", "JAN TESTOWY", "PLN", AccountType.CREDIT))));
        when(provider.transactions("v-1", null)).thenReturn(List.of(
                transaction("eb:1", "2026-12-01", "5.00", TransactionDirection.OUTBOUND),
                transaction("eb:2", "2026-12-02", "6.00", TransactionDirection.OUTBOUND)));
        UUID renewed = UUID.fromString(connections.finish(userId, states.getValue(), "code-2", null).getId());

        List<BankAccount> accounts = accountRepository.findByUserId(userId);
        assertThat(accounts).hasSize(2).allSatisfy(each -> assertThat(each.getConnection().getId()).isEqualTo(renewed));
        assertThat(accounts).filteredOn(each -> each.getIban() == null).singleElement()
                .satisfies(each -> assertThat(each.isActive()).isFalse());
        BankAccount carriedOn = accounts.stream().filter(each -> each.getIban() != null).findFirst().orElseThrow();
        assertThat(transactionsOf(carriedOn)).extracting(Transaction::getExternalId).containsExactly("eb:1", "eb:2");
        verify(provider).end("session-1");
        verify(provider, never()).end("session-2");
        assertThat(connectionRepository.findById(old).orElseThrow().getStatus().name()).isEqualTo("REVOKED");
    }

    @Test
    void disconnect_endsTheSessionAtTheBank_andForgetsIt() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", null, "Konto", "JAN TESTOWY", "PLN", AccountType.CURRENT));
        when(provider.transactions("u-1", null)).thenReturn(List.of());
        UUID id = UUID.fromString(connections.finish(userId, state, "code-1", null).getId());

        connections.disconnect(userId, id);

        verify(provider).end("session-1");
        BankConnection ended = connectionRepository.findById(id).orElseThrow();
        assertThat(ended.getStatus().name()).isEqualTo("REVOKED");
        assertThat(ended.getEncryptedSession()).isNull();
        assertThat(accountRepository.findByConnectionId(id)).hasSize(1);
    }

    @Test
    void disconnectAll_endsEverySessionOfTheUser() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", null, "Konto", "JAN TESTOWY", "PLN", AccountType.CURRENT));
        when(provider.transactions("u-1", null)).thenReturn(List.of());
        connections.finish(userId, state, "code-1", null);
        //One that was never approved has no session to end
        connections.start(userId, "Mock ASPSP", "PL");

        connections.disconnectAll(userId);

        verify(provider).end("session-1");
        assertThat(connectionRepository.findByUserId(userId)).hasSize(2)
                .allSatisfy(each -> assertThat(each.getEncryptedSession()).isNull());
    }

    @Test
    void disconnect_forgetsASessionThatCantBeReadAnymore() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", IBAN, "Konto osobiste", "JAN TESTOWY", "PLN", AccountType.CURRENT));
        UUID id = UUID.fromString(connections.finish(userId, state, "code-1", null).getId());
        BankConnection saved = connectionRepository.findById(id).orElseThrow();
        saved.setEncryptedSession("made with another key");
        connectionRepository.save(saved);

        connections.disconnect(userId, id);

        assertThat(connectionRepository.findById(id).orElseThrow().getEncryptedSession()).isNull();
    }

    @Test
    void anotherUsersConnection_cantBeSyncedOrDisconnected() {
        String state = startAndGetState();
        approvedWith(new Account("u-1", null, "Konto", "JAN TESTOWY", "PLN", AccountType.CURRENT));
        when(provider.transactions("u-1", null)).thenReturn(List.of());
        UUID id = UUID.fromString(connections.finish(userId, state, "code-1", null).getId());

        assertThatThrownBy(() -> connections.sync(UUID.randomUUID(), id))
                .isInstanceOf(com.trackit.bankaccountservice.exception.ResourceNotFoundException.class);
        assertThatThrownBy(() -> connections.disconnect(UUID.randomUUID(), id))
                .isInstanceOf(com.trackit.bankaccountservice.exception.ResourceNotFoundException.class);
        verify(provider, never()).end(anyString());
    }

    private String startAndGetState() {
        connections.start(userId, "Mock ASPSP", "PL");
        ArgumentCaptor<String> state = ArgumentCaptor.forClass(String.class);
        verify(provider, org.mockito.Mockito.atLeastOnce()).start(eq(MOCK), state.capture(), any());
        return state.getValue();
    }

    private void approvedWith(Account... accounts) {
        when(provider.finish("code-1")).thenReturn(new Session("session-1", Instant.parse("2027-06-17T11:50:00Z"), List.of(accounts)));
    }

    private static BankTransactionData transaction(String id, String day, String amount, TransactionDirection direction) {
        return new BankTransactionData(id, LocalDate.parse(day), null, new BigDecimal(amount), direction, "PLN", "Opis",
                null, null, null);
    }

    private List<Transaction> transactionsOf(BankAccount account) {
        return transactionRepository.findAll().stream()
                .filter(each -> each.getAccount().getId().equals(account.getId()))
                .sorted(java.util.Comparator.comparing(Transaction::getBookingDate))
                .toList();
    }
}

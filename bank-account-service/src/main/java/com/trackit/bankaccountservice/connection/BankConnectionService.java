package com.trackit.bankaccountservice.connection;

import com.trackit.bankaccountservice.connection.BankDataProvider.Account;
import com.trackit.bankaccountservice.connection.BankDataProvider.Bank;
import com.trackit.bankaccountservice.connection.BankDataProvider.Session;
import com.trackit.bankaccountservice.dto.BankConnectionResponseDTO;
import com.trackit.bankaccountservice.dto.BankResponseDTO;
import com.trackit.bankaccountservice.dto.ConnectResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.model.AuthState;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.BankConnection;
import com.trackit.bankaccountservice.model.ConnectionStatus;
import com.trackit.bankaccountservice.model.SyncTrigger;
import com.trackit.bankaccountservice.repository.AuthStateRepository;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.BankConnectionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Connecting a bank: the user is sent to the bank with a one-time state value, and the code the bank sends back
 * is exchanged for a session. The session is stored encrypted and the first sync runs right away, because the
 * whole history is only available shortly after the user approved.
 */
@Service
public class BankConnectionService {

    private static final Logger log = LoggerFactory.getLogger(BankConnectionService.class);
    private static final Duration STATE_LIFETIME = Duration.ofMinutes(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final BankDataProvider provider;
    private final BankConnectionRepository connectionRepository;
    private final AuthStateRepository stateRepository;
    private final BankAccountRepository accountRepository;
    private final BankSyncService syncService;
    private final SessionCipher cipher;
    private final TransactionTemplate inTransaction;
    private final Clock clock;
    private final EnableBankingProperties properties;

    public BankConnectionService(BankDataProvider provider, BankConnectionRepository connectionRepository,
                                 AuthStateRepository stateRepository, BankAccountRepository accountRepository,
                                 BankSyncService syncService, SessionCipher cipher, TransactionTemplate inTransaction,
                                 Clock clock, EnableBankingProperties properties) {
        this.provider = provider;
        this.connectionRepository = connectionRepository;
        this.stateRepository = stateRepository;
        this.accountRepository = accountRepository;
        this.syncService = syncService;
        this.cipher = cipher;
        this.inTransaction = inTransaction;
        this.clock = clock;
        this.properties = properties;
    }

    public List<BankResponseDTO> banks(UUID userId, String country) {
        requireOpenTo(userId);
        return provider.banks(country).stream()
                .sorted(Comparator.comparing(Bank::name, String.CASE_INSENSITIVE_ORDER))
                .map(bank -> {
                    BankResponseDTO response = new BankResponseDTO();
                    response.setName(bank.name());
                    response.setCountry(bank.country());
                    response.setLogo(bank.logo());
                    return response;
                }).toList();
    }

    public List<BankConnectionResponseDTO> connections(UUID userId) {
        //Ones the user never finished approving aren't connections
        return connectionRepository.findByUserId(userId).stream()
                .filter(connection -> connection.getStatus() != ConnectionStatus.PENDING)
                .sorted(Comparator.comparing(BankConnection::getCreatedAt))
                .map(BankConnectionService::toDTO).toList();
    }

    public ConnectResponseDTO start(UUID userId, String bankName, String country) {
        requireOpenTo(userId);
        Bank bank = provider.banks(country).stream().filter(each -> each.name().equals(bankName)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("TrackIt can't connect to this bank"));

        BankConnection connection = new BankConnection();
        connection.setUserId(userId);
        connection.setInstitutionId(bank.name());
        connection.setInstitutionName(bank.name());
        connection.setCountry(bank.country());
        connection.setStatus(ConnectionStatus.PENDING);
        connectionRepository.save(connection);

        AuthState state = new AuthState();
        state.setState(randomState());
        state.setUserId(userId);
        state.setConnection(connection);
        state.setExpiresAt(clock.instant().plus(STATE_LIFETIME));
        stateRepository.save(state);

        //As long as the bank allows, less a little so that the clocks don't disagree
        Instant consentUntil = clock.instant().plus(bank.maximumConsent()).minus(Duration.ofMinutes(10));
        String url = provider.start(bank, state.getState(), consentUntil);
        return new ConnectResponseDTO(connection.getId().toString(), url);
    }

    public BankConnectionResponseDTO finish(UUID userId, String stateValue, String code, String error) {
        AuthState state = stateRepository.findById(stateValue)
                .filter(found -> found.getUserId().equals(userId))
                .orElseThrow(() -> new IllegalArgumentException("This answer from the bank doesn't belong to a connection you started"));
        if (state.getUsedAt() != null) throw new IllegalArgumentException("This answer from the bank was already used");
        if (clock.instant().isAfter(state.getExpiresAt())) {
            throw new IllegalArgumentException("Connecting took too long. Start again.");
        }
        state.setUsedAt(clock.instant());
        stateRepository.save(state);

        BankConnection connection = connectionRepository.findById(state.getConnection().getId()).orElseThrow();
        if (code == null || code.isBlank() || error != null) {
            //Its one-time value goes with it
            connectionRepository.delete(connection);
            throw new IllegalArgumentException("The bank didn't give access, so nothing was connected");
        }

        Session session = provider.finish(code);
        if (session.accounts().isEmpty()) {
            //Until there's a contract, Enable Banking leaves out every account that wasn't linked there first
            endAtTheBank(session::id, connection.getId());
            connectionRepository.delete(connection);
            throw new IllegalArgumentException("The bank didn't share any accounts, so nothing was connected. "
                    + "Each account has to be linked at Enable Banking first.");
        }
        Set<BankConnection> renewed = new HashSet<>();
        inTransaction.executeWithoutResult(status -> {
            connection.setEncryptedSession(cipher.encrypt(session.id()));
            connection.setStatus(ConnectionStatus.ACTIVE);
            connection.setExpiresAt(LocalDateTime.ofInstant(session.consentUntil(), ZoneOffset.UTC));
            connectionRepository.save(connection);
            session.accounts().forEach(account -> attach(connection, account).ifPresent(renewed::add));
        });
        log.info("Bank connected - connection: {}, accounts: {}", connection.getId(), session.accounts().size());
        BankConnectionResponseDTO synced = toDTO(syncService.sync(connection.getId(), SyncTrigger.MANUAL));
        //The new consent replaces the old one, unless some accounts are still read with that
        renewed.stream().filter(old -> accountRepository.findByConnectionId(old.getId()).stream().noneMatch(BankAccount::isActive))
                .forEach(old -> disconnect(userId, old.getId()));
        return synced;
    }

    public BankConnectionResponseDTO sync(UUID userId, UUID connectionId) {
        find(userId, connectionId);
        return toDTO(syncService.sync(connectionId, SyncTrigger.MANUAL));
    }

    /** Ends the consent. The accounts and their history stay. */
    public void disconnect(UUID userId, UUID connectionId) {
        BankConnection connection = find(userId, connectionId);
        if (connection.getEncryptedSession() != null) {
            endAtTheBank(() -> cipher.decrypt(connection.getEncryptedSession()), connectionId);
        }
        connection.setEncryptedSession(null);
        connection.setStatus(ConnectionStatus.REVOKED);
        connectionRepository.save(connection);
    }

    /** Before everything of the user is deleted */
    public void disconnectAll(UUID userId) {
        connectionRepository.findByUserId(userId).forEach(connection -> disconnect(userId, connection.getId()));
    }

    private void endAtTheBank(Supplier<String> session, UUID connectionId) {
        try {
            provider.end(session.get());
        } catch (ProviderException | BankingUnavailableException e) {
            //Already over at the bank, unreachable, or not readable anymore: it's forgotten here either way
            log.warn("Ending a session failed - connection: {}", connectionId);
        }
    }

    //An account the user already has, from a file or an earlier connection, is carried on rather than made twice
    //Answers with the connection it was read with until now, if that one still works.
    private Optional<BankConnection> attach(BankConnection connection, Account account) {
        BankAccount existing = findExisting(connection, account).orElse(null);
        BankAccount saved = existing != null ? existing : newAccount(connection, account);
        Optional<BankConnection> before = Optional.ofNullable(saved.getConnection())
                .filter(each -> each.getStatus() == ConnectionStatus.ACTIVE);
        saved.setConnection(connection);
        saved.setExternalAccountId(account.ref());
        if (account.owner() != null) saved.setOwnerName(account.owner());
        //Renewing access doesn't reopen what the user closed
        if (before.isEmpty()) saved.setActive(true);
        accountRepository.save(saved);
        return before;
    }

    private Optional<BankAccount> findExisting(BankConnection connection, Account account) {
        if (account.iban() != null) {
            return accountRepository.findByUserIdAndIban(connection.getUserId(), account.iban())
                    .filter(found -> found.getCurrency().equals(account.currency()));
        }
        //A card has no number to go by, so it's the only one at this bank with the same name, kind and currency
        List<BankAccount> alike = accountRepository.findByUserId(connection.getUserId()).stream()
                .filter(each -> each.getIban() == null && each.getConnection() != null
                        && !each.getConnection().getId().equals(connection.getId())
                        && each.getConnection().getInstitutionId().equals(connection.getInstitutionId())
                        && each.getConnection().getCountry().equals(connection.getCountry())
                        && each.getCurrency().equals(account.currency()) && each.getAccountType() == account.type()
                        && each.getName().equals(nameOf(connection, account))).toList();
        return alike.size() == 1 ? Optional.of(alike.getFirst()) : Optional.empty();
    }

    private static BankAccount newAccount(BankConnection connection, Account account) {
        BankAccount created = new BankAccount();
        created.setUserId(connection.getUserId());
        created.setIban(account.iban());
        created.setName(nameOf(connection, account));
        created.setCurrency(account.currency());
        created.setAccountType(account.type());
        return created;
    }

    private static String nameOf(BankConnection connection, Account account) {
        String ending = account.iban() == null ? "" : " ··" + account.iban().substring(Math.max(0, account.iban().length() - 4));
        String name = account.name() != null ? account.name() : connection.getInstitutionName() + " " + account.currency();
        return name + ending;
    }

    private void requireOpenTo(UUID userId) {
        if (!properties.openToEveryone() && !connectionRepository.existsByUserIdAndStatusNot(userId, ConnectionStatus.PENDING)) {
            throw new ConnectingNotOpenException();
        }
    }

    private BankConnection find(UUID userId, UUID connectionId) {
        return connectionRepository.findByIdAndUserId(connectionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Connection not found: " + connectionId));
    }

    private static String randomState() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static BankConnectionResponseDTO toDTO(BankConnection connection) {
        BankConnectionResponseDTO response = new BankConnectionResponseDTO();
        response.setId(connection.getId().toString());
        response.setBankName(connection.getInstitutionName());
        response.setCountry(connection.getCountry());
        response.setStatus(connection.getStatus().name());
        response.setConsentExpiresAt(connection.getExpiresAt() == null ? null : connection.getExpiresAt().toString());
        response.setLastSyncedAt(connection.getLastSyncedAt() == null ? null : connection.getLastSyncedAt().toString());
        response.setLastError(connection.getLastError());
        response.setCreatedAt(connection.getCreatedAt() == null ? null : connection.getCreatedAt().toString());
        return response;
    }
}

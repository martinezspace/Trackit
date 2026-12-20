package com.trackit.bankaccountservice.connection;

import com.trackit.bankaccountservice.connection.BankDataProvider.Balance;
import com.trackit.bankaccountservice.connection.BankDataProvider.BankTransactionData;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.BankConnection;
import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.ConnectionStatus;
import com.trackit.bankaccountservice.model.SyncTrigger;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.BankConnectionRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.service.SyncLogService;
import com.trackit.bankaccountservice.service.TransactionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Fetches new transactions and balances of a connection. A sync goes back a few days, so that late bookings
 * aren't missed, and keeps only what the account doesn't have. Every sync is recorded in sync_logs.
 */
@Service
public class BankSyncService {

    private static final Logger log = LoggerFactory.getLogger(BankSyncService.class);
    private static final int OVERLAP_DAYS = 5;

    private final BankDataProvider provider;
    private final BankConnectionRepository connectionRepository;
    private final BankAccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final SyncLogService syncLogService;
    private final TransactionService transactionService;
    private final TransactionTemplate inTransaction;
    private final Clock clock;

    public BankSyncService(BankDataProvider provider, BankConnectionRepository connectionRepository,
                           BankAccountRepository accountRepository, TransactionRepository transactionRepository,
                           SyncLogService syncLogService, TransactionService transactionService,
                           TransactionTemplate inTransaction, Clock clock) {
        this.provider = provider;
        this.connectionRepository = connectionRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.syncLogService = syncLogService;
        this.transactionService = transactionService;
        this.inTransaction = inTransaction;
        this.clock = clock;
    }

    //Not right after starting, so that restarting the service doesn't use up the bank's few fetches a day
    @Scheduled(fixedDelayString = "${enable-banking.sync-interval-hours}",
            initialDelayString = "${enable-banking.sync-interval-hours}", timeUnit = TimeUnit.HOURS)
    public void syncAllActive() {
        connectionRepository.findByStatus(ConnectionStatus.ACTIVE).forEach(connection -> {
            try {
                sync(connection.getId(), SyncTrigger.SCHEDULED);
            } catch (RuntimeException e) {
                log.error("Scheduled sync failed - connection: {}", connection.getId(), e);
            }
        });
    }

    /** Failures are recorded on the connection and in its sync log, not thrown. */
    public BankConnection sync(UUID connectionId, SyncTrigger trigger) {
        BankConnection connection = connectionRepository.findById(connectionId).orElseThrow();
        LocalDateTime now = LocalDateTime.now(clock);
        if (connection.getStatus() == ConnectionStatus.ACTIVE && connection.getExpiresAt() != null
                && now.isAfter(connection.getExpiresAt())) {
            connection.setStatus(ConnectionStatus.EXPIRED);
            connection.setLastError("The bank's consent has ended. Connect the bank again.");
            return connectionRepository.save(connection);
        }
        if (connection.getStatus() != ConnectionStatus.ACTIVE) {
            throw new IllegalArgumentException("This connection has ended. Connect the bank again.");
        }

        UUID logId = UUID.fromString(syncLogService.startSync(connectionId, connection.getUserId(), trigger).getId());
        //The first sync asks for everything the bank gives
        LocalDate from = connection.getLastSyncedAt() == null ? null
                : connection.getLastSyncedAt().toLocalDate().minusDays(OVERLAP_DAYS);
        int fetched = 0;
        int added = 0;
        try {
            //A closed account isn't updated
            for (BankAccount account : accountRepository.findByConnectionId(connectionId).stream()
                    .filter(BankAccount::isActive).toList()) {
                List<BankTransactionData> transactions = provider.transactions(account.getExternalAccountId(), from);
                Optional<Balance> balance = provider.balance(account.getExternalAccountId());
                fetched += transactions.size();
                added += inTransaction.execute(status -> save(account.getId(), transactions, balance.orElse(null)));
            }
            connection.setLastSyncedAt(now);
            connection.setLastError(null);
            syncLogService.completeSyncLog(logId, fetched, added, 0);
        } catch (ProviderException e) {
            connection.setLastError(e.getMessage());
            if (e.sessionEnded()) connection.setStatus(ConnectionStatus.EXPIRED);
            syncLogService.failSyncLog(logId, e.getMessage());
        }
        BankConnection saved = connectionRepository.save(connection);
        //Rules only fill in what has no category, so the user's own choices stay
        if (added > 0) transactionService.reapplyRules(connection.getUserId());
        return saved;
    }

    private int save(UUID accountId, List<BankTransactionData> fetched, Balance balance) {
        BankAccount account = accountRepository.findById(accountId).orElseThrow();
        Set<String> existing = transactionRepository.findExternalIds(accountId);
        List<BankTransactionData> fresh = fetched.stream()
                .filter(each -> each.bookedOn() != null && !existing.contains(each.externalId()))
                .toList();

        //What a statement file already brought in is matched one to one on day, amount and direction
        Map<String, Integer> fromFiles = new HashMap<>();
        fresh.stream().map(BankTransactionData::bookedOn).min(Comparator.naturalOrder()).ifPresent(earliest ->
                transactionRepository.findByAccount_IdAndBatchIsNotNullAndBookingDateGreaterThanEqual(accountId, earliest)
                        .forEach(each -> fromFiles.merge(key(each.getBookingDate(), each.getAmount(), each.getDirection()), 1, Integer::sum)));

        List<Transaction> added = new ArrayList<>();
        for (BankTransactionData each : fresh) {
            String key = key(each.bookedOn(), each.amount(), each.direction());
            if (fromFiles.getOrDefault(key, 0) > 0) {
                fromFiles.merge(key, -1, Integer::sum);
                continue;
            }
            added.add(toTransaction(account, each));
        }
        transactionRepository.saveAll(added);

        if (balance != null) {
            account.setCurrentBalance(balance.amount());
            account.setBalanceUpdatedAt(balance.on().atStartOfDay());
            account.setAvailableBalance(null);
            accountRepository.save(account);
        }
        return added.size();
    }

    private static String key(LocalDate day, BigDecimal amount, TransactionDirection direction) {
        return day + "|" + amount.stripTrailingZeros().toPlainString() + "|" + direction;
    }

    private static Transaction toTransaction(BankAccount account, BankTransactionData data) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setUserId(account.getUserId());
        transaction.setExternalId(data.externalId());
        transaction.setAmount(data.amount());
        transaction.setDirection(data.direction());
        transaction.setCurrency(data.currency() == null ? account.getCurrency() : data.currency());
        transaction.setBookingDate(data.bookedOn());
        transaction.setValueDate(data.valueDate());
        transaction.setDescription(data.description());
        transaction.setMerchantName(data.counterparty());
        transaction.setCounterpartyAccount(data.counterpartyAccount() == null || data.counterpartyAccount().length() > 34
                ? null : data.counterpartyAccount());
        transaction.setBalanceAfter(data.balanceAfter());
        transaction.setCategorizationStatus(CategorizationStatus.UNCATEGORIZED);
        transaction.setManual(false);
        return transaction;
    }
}

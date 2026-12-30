package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface InvestmentTransactionRepository extends JpaRepository<InvestmentTransaction, UUID> {

    //All Active transactions for an account - transaction history view
    //Excludes cancelled transactions
    List<InvestmentTransaction> findByAccount_IdAndCancelledAtIsNull(UUID accountId);

    //Transactions for a specific instrument in an account
    //Used when showing transaction history per instrument
    List<InvestmentTransaction> findByAccount_IdAndInstrument_IdAndCancelledAtIsNull(UUID accountId, UUID instrumentId);

    //Ownership check - verify transaction belongs to users account
    Optional<InvestmentTransaction> findByIdAndAccount_Id(UUID id, UUID accountId);

    //Duplicate check during CSV import
    //Cancelled rows are ignored, so a cancelled import can be repeated
    boolean existsByAccount_IdAndExternalIdAndCancelledAtIsNull(UUID accountId, String externalId);

    //All transactions from a specific batch
    //Used when cancelling a batch - mark all its transactions as cancelled
    List<InvestmentTransaction> findByBatch_Id(UUID batchId);

    int countByBatch_IdAndCancelledAtIsNull(UUID batchId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM InvestmentTransaction t WHERE t.account.id = :accountId")
    void deleteForAccount(UUID accountId);

    //For merged instruments. Cancelled ones too, so that an undone merge leaves nothing behind.
    List<InvestmentTransaction> findByAccount_IdAndInstrument_IdIn(UUID accountId, Collection<UUID> instrumentIds);

    List<InvestmentTransaction> findByAccount_UserIdAndOriginalInstrument_Id(UUID userId, UUID instrumentId);

    //Of every account of the user, to find where moved shares arrived
    List<InvestmentTransaction> findByAccount_UserIdAndTransactionTypeAndCancelledAtIsNull(
            UUID userId, TransactionType transactionType);

    //The oldest transaction decides how far back exchange rates are needed
    @Query("""
            SELECT MIN(t.transactionDate) FROM InvestmentTransaction t
            WHERE t.account.id = :accountId AND t.cancelledAt IS NULL
            """)
    Optional<LocalDate> findFirstDate(UUID accountId);

    @Query("""
            SELECT MAX(t.transactionDate) FROM InvestmentTransaction t
            WHERE t.account.id = :accountId AND t.cancelledAt IS NULL
            """)
    Optional<LocalDate> findLastDate(UUID accountId);

    //The kinds of transactions that files in one format brought into an account
    @Query("""
            SELECT DISTINCT t.transactionType FROM InvestmentTransaction t
            WHERE t.account.id = :accountId AND t.batch.brokerFormat = :format AND t.cancelledAt IS NULL
            """)
    Set<TransactionType> findTypes(UUID accountId, BrokerFormat format);

    //Accounts to recalculate when something about the instrument changes
    @Query("""
            SELECT DISTINCT t.account.id FROM InvestmentTransaction t
            WHERE t.instrument.id = :instrumentId AND t.cancelledAt IS NULL
              AND t.transactionType IN (TransactionType.BUY, TransactionType.TRANSFER_IN, TransactionType.TRANSFER_OUT,
                                        TransactionType.SELL)
            ORDER BY t.account.id
            """)
    List<UUID> findAccountsTrading(UUID instrumentId);

    //How often an instrument was traded in a currency, by everyone. Moved shares weren't traded.
    @Query("""
            SELECT COUNT(t) FROM InvestmentTransaction t
            WHERE t.instrument.id = :instrumentId AND t.priceCurrency = :currency AND t.cancelledAt IS NULL
              AND t.transactionType IN (TransactionType.BUY, TransactionType.SELL)
            """)
    long countTrades(UUID instrumentId, String currency);

    //Trades without any lots, e.g. after an update that cleared the calculated tables
    @Query("""
            SELECT DISTINCT t.account.id FROM InvestmentTransaction t
            WHERE t.cancelledAt IS NULL
              AND t.transactionType IN (TransactionType.BUY, TransactionType.TRANSFER_IN, TransactionType.TRANSFER_OUT,
                                        TransactionType.SELL)
              AND NOT EXISTS (SELECT 1 FROM Lot l WHERE l.account = t.account)
              AND NOT EXISTS (SELECT 1 FROM LotSale s WHERE s.account = t.account)
            """)
    List<UUID> findAccountsWithoutLots();
}

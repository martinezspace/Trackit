package com.trackit.investmentservice.repository;

import com.trackit.investmentservice.model.InvestmentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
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
}

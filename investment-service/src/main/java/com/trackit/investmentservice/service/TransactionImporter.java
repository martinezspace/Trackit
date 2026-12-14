package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.model.ImportBatch;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

//Saves one row. Separate bean, so that each row gets its own database transaction:
//a row either lands completely, with its instrument, or not at all.
@Service
@RequiredArgsConstructor
public class TransactionImporter {

    private final InvestmentTransactionRepository transactionRepository;
    private final InstrumentMatcher instrumentMatcher;

    //Returns false when the account already has this transaction
    @Transactional
    public boolean save(ParsedTransaction parsed, ImportBatch batch, InvestmentAccount account) {
        if (transactionRepository.existsByAccount_IdAndExternalIdAndCancelledAtIsNull(
                account.getId(), parsed.getExternalId())) {
            return false;
        }

        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(account);
        transaction.setBatch(batch);
        transaction.setInstrument(instrumentMatcher.findOrCreate(parsed, batch.getBrokerFormat()));
        transaction.setExternalId(parsed.getExternalId());
        transaction.setTransactionType(parsed.getTransactionType());
        transaction.setTransactionDate(parsed.getTransactionDate());
        transaction.setTransactionTime(parsed.getTransactionTime());
        transaction.setQuantity(parsed.getQuantity());
        transaction.setPrice(parsed.getPrice());
        transaction.setPriceCurrency(parsed.getPriceCurrency());
        transaction.setAmount(parsed.getAmount());
        transaction.setCurrency(parsed.getCurrency() != null ? parsed.getCurrency() : account.getCurrency());
        transaction.setFee(parsed.getFee());
        transaction.setTax(parsed.getTax());
        transaction.setTaxCurrency(parsed.getTaxCurrency());
        transactionRepository.save(transaction);
        return true;
    }
}

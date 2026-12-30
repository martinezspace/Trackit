package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.model.BrokerFormat;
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
    private final ImportRun importRun;

    public enum Outcome { SAVED, DUPLICATE, IMPORT_STOPPED }

    @Transactional
    public Outcome save(ParsedTransaction parsed, ImportBatch batch, InvestmentAccount account) {
        if (!importRun.progress(batch.getId())) return Outcome.IMPORT_STOPPED;

        if (transactionRepository.existsByAccount_IdAndExternalIdAndCancelledAtIsNull(
                account.getId(), parsed.getExternalId())) {
            return Outcome.DUPLICATE;
        }

        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(account);
        transaction.setBatch(batch);
        transaction.setInstrument(batch.getBrokerFormat() == BrokerFormat.OTHER
                ? instrumentMatcher.findOrCreateFor(account, parsed)
                : instrumentMatcher.findOrCreate(parsed, batch.getBrokerFormat()));
        transaction.setExternalId(parsed.getExternalId());
        transaction.setTransactionType(parsed.getTransactionType());
        transaction.setTransactionDate(parsed.getTransactionDate());
        transaction.setTransactionTime(parsed.getTransactionTime());
        transaction.setPositionId(parsed.getPositionId());
        transaction.setQuantity(parsed.getQuantity());
        transaction.setPrice(parsed.getPrice());
        transaction.setPriceCurrency(parsed.getPriceCurrency());
        transaction.setAmount(parsed.getAmount());
        transaction.setCurrency(parsed.getCurrency() != null ? parsed.getCurrency() : account.getCurrency());
        transaction.setFee(parsed.getFee());
        transaction.setTax(parsed.getTax());
        transaction.setTaxCurrency(parsed.getTaxCurrency());
        transactionRepository.save(transaction);
        return Outcome.SAVED;
    }
}

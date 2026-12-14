package com.trackit.investmentservice.mapper;

import com.trackit.investmentservice.dto.InvestmentTransactionResponseDTO;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InvestmentTransaction;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class InvestmentTransactionMapper {

    //Entity => ResponseDTO
    public InvestmentTransactionResponseDTO toResponseDTO(InvestmentTransaction transaction) {
        InvestmentTransactionResponseDTO response = new InvestmentTransactionResponseDTO();

        response.setId(transaction.getId().toString());
        response.setAccountId(transaction.getAccount().getId().toString());

        //Navigate ManyToOne relationship to get instrument details
        Instrument instrument = transaction.getInstrument();
        if (instrument != null) {
            response.setInstrumentId(instrument.getId().toString());
            response.setInstrumentName(instrument.getName());
            response.setInstrumentTicker(instrument.getTicker());
            response.setIsin(instrument.getIsin());
        }

        response.setExternalId(transaction.getExternalId());
        response.setTransactionType(transaction.getTransactionType().name());

        //BigDecimal => String to avoid floating points issues in JSON
        response.setQuantity(toPlainString(transaction.getQuantity()));
        response.setPrice(toPlainString(transaction.getPrice()));
        response.setPriceCurrency(transaction.getPriceCurrency());
        response.setAmount(transaction.getAmount().toPlainString());
        response.setCurrency(transaction.getCurrency());
        response.setFee(toPlainString(transaction.getFee()));
        response.setTax(toPlainString(transaction.getTax()));
        response.setTaxCurrency(transaction.getTaxCurrency());

        response.setTransactionDate(transaction.getTransactionDate().toString());
        response.setTransactionTime(transaction.getTransactionTime() != null
                ? transaction.getTransactionTime().toString()
                : null);
        response.setCancelled(transaction.isCancelled());
        response.setCreatedAt(transaction.getCreatedAt() != null
                ? transaction.getCreatedAt().toString()
                : null);

        return response;
    }

    private String toPlainString(BigDecimal value) {
        return value != null ? value.toPlainString() : null;
    }
}

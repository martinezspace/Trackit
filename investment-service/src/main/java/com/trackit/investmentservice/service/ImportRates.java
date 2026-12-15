package com.trackit.investmentservice.service;

import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

//Loads the exchange rates an account's transactions need
//Kept apart from HoldingService, so that waiting for NBP never holds a database transaction open
@Component
@RequiredArgsConstructor
public class ImportRates {

    private final InvestmentTransactionRepository transactionRepository;
    private final FxRateService fxRateService;

    public void loadFor(UUID accountId) {
        transactionRepository.findFirstDate(accountId).ifPresent(fxRateService::ensureSince);
    }
}

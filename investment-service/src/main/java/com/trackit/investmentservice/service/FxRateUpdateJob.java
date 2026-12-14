package com.trackit.investmentservice.service;

import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.LotRepository;
import com.trackit.investmentservice.repository.LotSaleRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

//Picks up new exchange rates, and recalculates accounts that had to wait for one or have no lots yet
@Component
@RequiredArgsConstructor
public class FxRateUpdateJob {

    private static final Logger log = LoggerFactory.getLogger(FxRateUpdateJob.class);

    private final FxRateService fxRateService;
    private final HoldingService holdingService;
    private final ImportRates importRates;
    private final InvestmentTransactionRepository transactionRepository;
    private final LotRepository lotRepository;
    private final LotSaleRepository lotSaleRepository;

    //Also at startup, because the computer may have been off at noon
    //NBP publishes around noon on working days. Later runs only matter when an earlier one failed.
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "${fx.update-cron}", zone = "Europe/Warsaw")
    public void update() {
        fxRateService.refresh();

        Set<UUID> accounts = new HashSet<>(lotRepository.findAccountsWithMissingRates());
        accounts.addAll(transactionRepository.findAccountsWithoutLots());
        accounts.addAll(lotSaleRepository.findAccountsWithMissingRates());
        for (UUID accountId : accounts) {
            try {
                importRates.loadFor(accountId);
                holdingService.recalculateHoldings(accountId);
            } catch (RuntimeException e) {
                log.error("Could not recalculate account {}", accountId, e);
            }
        }
    }
}

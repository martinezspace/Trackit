package com.trackit.investmentservice.bonds;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

//Picks up new rates of treasury bonds, and brings every account that has some up to today
@Component
@RequiredArgsConstructor
public class BondUpdateJob {

    private static final Logger log = LoggerFactory.getLogger(BondUpdateJob.class);

    private final MinistryClient ministryClient;
    private final BondRepository bondRepository;
    private final BondLedger ledger;

    //Also at startup, because the computer may have been off since yesterday
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "${bonds.update-cron}", zone = "Europe/Warsaw")
    public void update() {
        boolean changed = loadNewFile();
        for (UUID accountId : bondRepository.findAccounts()) {
            try {
                ledger.settle(accountId, changed);
            } catch (RuntimeException e) {
                log.error("Could not bring the bonds of account {} up to date", accountId, e);
            }
        }
    }

    //Without the ministry, what's known already still counts, and the next run tries again
    private boolean loadNewFile() {
        try {
            Optional<String> file = ministryClient.findFile();
            if (file.isEmpty()) log.warn("The Ministry of Finance lists no file with bonds");
            if (file.isEmpty() || bondRepository.isLoaded(file.get())) return false;
            Collection<BondSeries> series = ministryClient.load(file.get());
            bondRepository.saveSeries(series, file.get());
            log.info("Loaded {} series of treasury bonds", series.size());
            return true;
        } catch (IOException | RuntimeException e) {
            log.warn("Rates of treasury bonds not loaded: {}", e.toString());
            return false;
        }
    }
}

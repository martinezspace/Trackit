package com.trackit.investmentservice.property;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

//Values flats again once a month, and those whose first estimate didn't work
@Component
@RequiredArgsConstructor
public class PropertyEstimateJob {

    private static final Logger log = LoggerFactory.getLogger(PropertyEstimateJob.class);
    private static final int MOST_FAILURES = 3;

    private final PropertyRepository repository;
    private final PropertyService service;
    private final Clock clock;

    //Also at startup, because the computer may have been off at night
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "${property.update-cron}", zone = "Europe/Warsaw")
    public void update() {
        int failures = 0;
        for (Property property : repository.findToEstimate(LocalDate.now(clock).minusMonths(1))) {
            if (!property.canBeEstimated()) continue;
            try {
                service.estimate(property);
            } catch (RuntimeException e) {
                log.warn("Property {} not valued: {}", property.id(), e.getClass().getSimpleName());
                //The register is down, so the rest waits for the next night
                if (++failures == MOST_FAILURES) return;
            }
        }
    }
}

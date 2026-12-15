package com.trackit.investmentservice.fx;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

//Keeps an unbroken run of NBP rates, from before the oldest trade until today
@Service
@RequiredArgsConstructor
public class FxRateService {

    private static final Logger log = LoggerFactory.getLogger(FxRateService.class);

    //NBP has no table A before this day
    private static final LocalDate FIRST_PUBLISHED = LocalDate.of(2002, 1, 2);

    //Enough to always include a working day, also around Christmas and Easter
    private static final int MARGIN_DAYS = 14;

    private final NbpClient nbpClient;
    private final FxRateRepository repository;
    private final Clock clock;

    //The last day up to which NBP confirmed there is nothing newer
    private volatile LocalDate checkedUntil;

    public FxRates load(Collection<String> currencies) {
        LocalDate last = repository.findLastDate().orElse(null);
        LocalDate completeUntil = last == null || (checkedUntil != null && checkedUntil.isAfter(last)) ? checkedUntil : last;
        return new FxRates(repository.find(currencies), includingWeekend(completeUntil));
    }

    //Every rate needed to convert amounts since this date, including the last ones before it
    public List<FxRate> getSince(LocalDate date) {
        ensureSince(date);
        return repository.findSince(date.minusDays(MARGIN_DAYS));
    }

    //Makes sure there is a rate before this date, and every rate since
    //Returns false when NBP can't be reached. Whatever was loaded before that is kept.
    public synchronized boolean ensureSince(LocalDate date) {
        try {
            LocalDate today = LocalDate.now(clock);
            LocalDate start = latest(date.minusDays(MARGIN_DAYS), FIRST_PUBLISHED);
            if (repository.findLastDate().isEmpty()) {
                loadForwards(start, today);
                return true;
            }
            loadNewest(today);
            LocalDate first = repository.findFirstDate().orElseThrow();
            if (!first.isBefore(date) && first.isAfter(start)) {
                loadBackwards(start, first.minusDays(1));
            }
            return true;
        } catch (RuntimeException e) {
            log.warn("Could not load NBP rates: {}", e.getMessage());
            return false;
        }
    }

    //Adds what was published since the last time. Does nothing before the first import.
    public synchronized boolean refresh() {
        try {
            if (repository.findLastDate().isEmpty()) return true;
            loadNewest(LocalDate.now(clock));
            return true;
        } catch (RuntimeException e) {
            log.warn("Could not load NBP rates: {}", e.getMessage());
            return false;
        }
    }

    private void loadNewest(LocalDate today) {
        LocalDate next = repository.findLastDate().orElseThrow().plusDays(1);
        if (!next.isAfter(today)) loadForwards(next, today);
    }

    //Both directions grow from what is already there, so a failure halfway never leaves a gap
    private void loadForwards(LocalDate from, LocalDate today) {
        for (LocalDate start = from; !start.isAfter(today); start = start.plusDays(NbpClient.MAX_DAYS)) {
            LocalDate end = earliest(start.plusDays(NbpClient.MAX_DAYS - 1), today);
            repository.saveNew(nbpClient.getRates(start, end));
        }
        //Today's rate comes out around noon, so only yesterday is certain
        checkedUntil = today.minusDays(1);
    }

    private void loadBackwards(LocalDate from, LocalDate to) {
        for (LocalDate end = to; !end.isBefore(from); end = end.minusDays(NbpClient.MAX_DAYS)) {
            LocalDate start = latest(end.minusDays(NbpClient.MAX_DAYS - 1), from);
            repository.saveNew(nbpClient.getRates(start, end));
        }
    }

    //Nothing is ever published on a weekend, so Friday's rates are complete until Sunday
    private static LocalDate includingWeekend(LocalDate date) {
        return date != null && date.getDayOfWeek() == DayOfWeek.FRIDAY ? date.plusDays(2) : date;
    }

    private static LocalDate earliest(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }

    private static LocalDate latest(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }
}

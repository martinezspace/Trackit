package com.trackit.investmentservice.fx;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(FxRateRepository.class)
class FxRateServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14); //Monday

    @Autowired
    private FxRateRepository repository;

    private FakeNbp nbp;
    private FxRateService service;

    @BeforeEach
    void setUp() {
        nbp = new FakeNbp();
        service = serviceOn(TODAY);
    }

    @Test
    void ensureSince_loadsEverything_inPeriodsNbpAccepts() {
        assertThat(service.ensureSince(LocalDate.of(2026, 1, 5))).isTrue();

        assertThat(nbp.requests).hasSize(4).allMatch(request -> request.days() <= NbpClient.MAX_DAYS);
        assertThat(repository.findFirstDate()).hasValueSatisfying(
                first -> assertThat(first).isBefore(LocalDate.of(2026, 1, 5)));
        assertThat(repository.findLastDate()).contains(TODAY);
    }

    @Test
    void getSince_startsBeforeTheDate_soThatEveryDayHasARate() {
        //A Sunday
        List<FxRate> rates = service.getSince(LocalDate.of(2026, 11, 15));

        assertThat(rates).first().satisfies(rate -> assertThat(rate.date()).isBefore(LocalDate.of(2026, 11, 14)));
        assertThat(rates).last().satisfies(rate -> assertThat(rate.date()).isEqualTo(TODAY));
    }

    @Test
    void ensureSince_asksNothing_whenRatesAreAlreadyThere() {
        service.ensureSince(LocalDate.of(2026, 11, 2));
        nbp.requests.clear();

        service.ensureSince(LocalDate.of(2026, 11, 20));

        assertThat(nbp.requests).isEmpty();
    }

    @Test
    void ensureSince_onlyLoadsTheOlderPart_whenAnOlderTradeArrives() {
        service.ensureSince(LocalDate.of(2026, 11, 2));
        LocalDate firstBefore = repository.findFirstDate().orElseThrow();
        nbp.requests.clear();

        service.ensureSince(LocalDate.of(2026, 10, 1));

        assertThat(nbp.requests).allMatch(request -> request.to().isBefore(firstBefore));
        assertThat(convert(LocalDate.of(2026, 10, 1))).isTrue();
    }

    @Test
    void ensureSince_leavesNoGap_whenNbpFailsHalfway() {
        nbp.failAfter = 1;
        assertThat(service.ensureSince(LocalDate.of(2026, 1, 5))).isFalse();
        assertThat(convert(LocalDate.of(2026, 12, 14))).isFalse();

        nbp.failAfter = Integer.MAX_VALUE;
        assertThat(service.ensureSince(LocalDate.of(2026, 1, 5))).isTrue();

        long workingDays = repository.findFirstDate().orElseThrow().datesUntil(TODAY.plusDays(1))
                .filter(FakeNbp::isWorkingDay).count();
        assertThat(repository.find(Set.of("USD"))).hasSize((int) workingDays);
        assertThat(convert(LocalDate.of(2026, 12, 14))).isTrue();
    }

    @Test
    void refresh_addsNewDays_butDoesNothingBeforeTheFirstImport() {
        service.refresh();
        assertThat(nbp.requests).isEmpty();

        service.ensureSince(LocalDate.of(2026, 12, 1));
        serviceOn(TODAY.plusDays(2)).refresh();

        assertThat(repository.findLastDate()).contains(TODAY.plusDays(2));
    }

    @Test
    void load_trustsFridaysRateOnMonday_afterARestart() {
        serviceOn(LocalDate.of(2026, 12, 11)).ensureSince(LocalDate.of(2026, 12, 1));

        assertThat(convert(LocalDate.of(2026, 12, 14))).isTrue();
        assertThat(convert(LocalDate.of(2026, 12, 15))).isFalse();
    }

    private boolean convert(LocalDate tradeDate) {
        return service.load(Set.of("USD")).convertTrade(BigDecimal.ONE, "USD", "PLN", tradeDate).isPresent();
    }

    private FxRateService serviceOn(LocalDate today) {
        Clock clock = Clock.fixed(today.atTime(15, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        return new FxRateService(nbp, repository, clock);
    }

    //Publishes a USD rate on every working day
    private static class FakeNbp extends NbpClient {

        record Request(LocalDate from, LocalDate to) {
            long days() {
                return from.datesUntil(to.plusDays(1)).count();
            }
        }

        private final List<Request> requests = new ArrayList<>();
        private int failAfter = Integer.MAX_VALUE;

        FakeNbp() {
            super("http://unused");
        }

        @Override
        public List<FxRate> getRates(LocalDate from, LocalDate to) {
            if (requests.size() >= failAfter) throw new IllegalStateException("NBP is down");
            requests.add(new Request(from, to));
            return from.datesUntil(to.plusDays(1))
                    .filter(FakeNbp::isWorkingDay)
                    .map(day -> new FxRate("USD", day, new BigDecimal("4")))
                    .toList();
        }

        static boolean isWorkingDay(LocalDate day) {
            return day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY;
        }
    }
}

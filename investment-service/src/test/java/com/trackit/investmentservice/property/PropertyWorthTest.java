package com.trackit.investmentservice.property;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PropertyWorthTest {

    private static final LocalDate BOUGHT = LocalDate.of(2026, 1, 1);

    @Test
    void on_goesStraightFromOneValueToTheNext_andStaysAfterTheLast() {
        PropertyWorth worth = worth("100", null, value("2026-01-01", "400000"), value("2026-01-11", "500000"));

        assertThat(worth.on(BOUGHT.minusDays(1))).isEmpty();
        assertThat(worth.on(BOUGHT)).contains(new BigDecimal("400000.00"));
        assertThat(worth.on(BOUGHT.plusDays(3))).contains(new BigDecimal("430000.00"));
        assertThat(worth.on(BOUGHT.plusDays(10))).contains(new BigDecimal("500000.00"));
        assertThat(worth.on(BOUGHT.plusYears(5))).contains(new BigDecimal("500000.00"));
        assertThat(worth.firstDay()).contains(BOUGHT);
    }

    @Test
    void on_countsOnlyTheUsersPart() {
        assertThat(worth("33.33", null, value("2026-01-01", "300000")).on(BOUGHT)).contains(new BigDecimal("99990.00"));
    }

    @Test
    void on_isEmpty_fromTheDayItWasSold() {
        PropertyWorth worth = worth("100", BOUGHT.plusDays(5), value("2026-01-01", "400000"));

        assertThat(worth.on(BOUGHT.plusDays(4))).isPresent();
        assertThat(worth.on(BOUGHT.plusDays(5))).isEmpty();
    }

    @Test
    void on_isEmpty_whenNothingIsKnownYet() {
        assertThat(worth("100", null).on(BOUGHT)).isEmpty();
        assertThat(worth("100", null).firstDay()).isEmpty();
    }

    private static PropertyWorth worth(String share, LocalDate soldOn, PropertyValue... values) {
        return new PropertyWorth(new Property(UUID.randomUUID(), UUID.randomUUID(), PropertyType.HOUSE, "House", null, null,
                new BigDecimal(share), soldOn, false, null), List.of(values));
    }

    private static PropertyValue value(String date, String value) {
        return PropertyValue.typedIn(LocalDate.parse(date), new BigDecimal(value), PropertyValue.Source.OWN);
    }
}

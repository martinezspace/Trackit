package com.trackit.investmentservice.property;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;

/**
 * What the user's part of a property is worth on any day, in zł. Between two known values it goes in a straight line,
 * so that years of growth don't land on one day, and after the last one it stays.
 */
final class PropertyWorth {

    private final NavigableMap<LocalDate, BigDecimal> values = new TreeMap<>();
    private final BigDecimal sharePct;
    private final LocalDate soldOn;

    PropertyWorth(Property property, List<PropertyValue> values) {
        values.forEach(each -> this.values.put(each.date(), each.value()));
        this.sharePct = property.sharePct();
        this.soldOn = property.soldOn();
    }

    //Empty before the first known value, and from the day it was sold, because the money is somewhere else by then
    Optional<BigDecimal> on(LocalDate date) {
        if (soldOn != null && !date.isBefore(soldOn)) return Optional.empty();
        Map.Entry<LocalDate, BigDecimal> before = values.floorEntry(date);
        if (before == null) return Optional.empty();
        Map.Entry<LocalDate, BigDecimal> after = values.higherEntry(date);
        if (after == null) return Optional.of(partOf(before.getValue()));
        BigDecimal passed = BigDecimal.valueOf(ChronoUnit.DAYS.between(before.getKey(), date));
        BigDecimal between = BigDecimal.valueOf(ChronoUnit.DAYS.between(before.getKey(), after.getKey()));
        return Optional.of(partOf(before.getValue()
                .add(after.getValue().subtract(before.getValue()).multiply(passed).divide(between, 10, RoundingMode.HALF_UP))));
    }

    Optional<LocalDate> firstDay() {
        return values.isEmpty() ? Optional.empty() : Optional.of(values.firstKey());
    }

    BigDecimal partOf(BigDecimal whole) {
        return whole.multiply(sharePct).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }
}

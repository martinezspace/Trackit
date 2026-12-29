package com.trackit.investmentservice.property;

import java.math.BigDecimal;
import java.time.LocalDate;

//What a whole property was worth on a day. The estimate is null unless that's where it came from.
public record PropertyValue(LocalDate date, BigDecimal value, Source source, Estimate estimate) {

    public enum Source { PAID, OWN, ESTIMATE }

    public static PropertyValue typedIn(LocalDate date, BigDecimal value, Source source) {
        return new PropertyValue(date, value, source, null);
    }

    public static PropertyValue estimated(LocalDate date, Estimate estimate) {
        return new PropertyValue(date, estimate.value(), Source.ESTIMATE, estimate);
    }
}

package com.trackit.analyticsservice.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;

// The months a chart shows, without gaps
record MonthRange(YearMonth from, YearMonth to) {

    MonthRange {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("'from' must not be after 'to'");
        }
    }

    boolean contains(LocalDate date) {
        YearMonth month = YearMonth.from(date);
        return (from == null || !month.isBefore(from)) && (to == null || !month.isAfter(to));
    }

    // From the first month with data to the last one
    static List<YearMonth> covering(Stream<LocalDate> dates) {
        List<YearMonth> months = dates.map(YearMonth::from).distinct().sorted().toList();
        if (months.isEmpty()) return List.of();
        YearMonth last = months.get(months.size() - 1);
        return Stream.iterate(months.get(0), month -> !month.isAfter(last), month -> month.plusMonths(1)).toList();
    }
}

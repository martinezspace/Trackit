package com.trackit.investmentservice.service;

import java.time.LocalDate;

//The change is counted from the end of the first day to the end of the last one
record Period(LocalDate from, LocalDate to) {
    boolean covers(LocalDate date) {
        return date.isAfter(from) && !date.isAfter(to);
    }

    //Until today when nothing else was asked for, because there's nothing to show after it
    static LocalDate end(LocalDate from, LocalDate to, LocalDate today) {
        LocalDate end = to == null || to.isAfter(today) ? today : to;
        if (from != null && !from.isBefore(end)) {
            throw new IllegalArgumentException("'from' must be before 'to' and before today");
        }
        return end;
    }
}

package com.trackit.bankaccountservice.budget;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;

//How long a budget lasts and when it starts: a month from a day of it, or a week from a weekday (1 is Monday)
public record BudgetPeriod(Kind kind, int startDay) {

    public enum Kind { MONTH, WEEK }

    public static final BudgetPeriod CALENDAR_MONTH = new BudgetPeriod(Kind.MONTH, 1);

    //Both days count
    public record Dates(LocalDate from, LocalDate to) {}

    public BudgetPeriod {
        if (startDay < 1 || startDay > (kind == Kind.WEEK ? 7 : 31)) {
            throw new IllegalArgumentException("The budget can't start on that day");
        }
    }

    //The one that day is in
    public Dates on(LocalDate day) {
        if (kind == Kind.WEEK) {
            LocalDate from = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.of(startDay)));
            return new Dates(from, from.plusDays(6));
        }
        YearMonth month = YearMonth.from(day);
        if (startIn(month).isAfter(day)) month = month.minusMonths(1);
        return new Dates(startIn(month), startIn(month.plusMonths(1)).minusDays(1));
    }

    public Dates before(Dates dates) {
        return on(dates.from().minusDays(1));
    }

    //The 31st is the last day of a shorter month
    private LocalDate startIn(YearMonth month) {
        return month.atDay(Math.min(startDay, month.lengthOfMonth()));
    }
}

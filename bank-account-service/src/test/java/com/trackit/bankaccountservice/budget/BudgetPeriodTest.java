package com.trackit.bankaccountservice.budget;

import com.trackit.bankaccountservice.budget.BudgetPeriod.Kind;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BudgetPeriodTest {

    @Test
    void on_startsOnTheChosenDayOfTheMonth_andEndsTheDayBeforeTheNextOne() {
        BudgetPeriod payday = new BudgetPeriod(Kind.MONTH, 10);

        assertThat(payday.on(day("2026-12-10"))).isEqualTo(dates("2026-12-10", "2027-01-09"));
        assertThat(payday.on(day("2026-12-09"))).isEqualTo(dates("2026-11-10", "2026-12-09"));
        assertThat(BudgetPeriod.CALENDAR_MONTH.on(day("2028-02-29"))).isEqualTo(dates("2028-02-01", "2028-02-29"));
    }

    @Test
    void on_startsOnTheLastDay_whenTheMonthIsShorter() {
        BudgetPeriod last = new BudgetPeriod(Kind.MONTH, 31);

        assertThat(last.on(day("2027-02-28"))).isEqualTo(dates("2027-02-28", "2027-03-30"));
        assertThat(last.on(day("2027-02-27"))).isEqualTo(dates("2027-01-31", "2027-02-27"));
        assertThat(last.on(day("2027-04-30"))).isEqualTo(dates("2027-04-30", "2027-05-30"));
    }

    @Test
    void periods_followEachOther_withoutADayTwiceOrMissing() {
        for (int start = 1; start <= 31; start++) {
            BudgetPeriod period = new BudgetPeriod(Kind.MONTH, start);
            BudgetPeriod.Dates later = period.on(day("2028-12-31"));
            for (int i = 0; i < 30; i++) {
                BudgetPeriod.Dates earlier = period.before(later);
                assertThat(earlier.to()).isEqualTo(later.from().minusDays(1));
                assertThat(period.on(later.to())).isEqualTo(later);
                assertThat(period.on(later.from())).isEqualTo(later);
                later = earlier;
            }
        }
    }

    @Test
    void on_isAWeekFromTheChosenWeekday() {
        //2026-12-30 is a Wednesday
        assertThat(new BudgetPeriod(Kind.WEEK, 1).on(day("2026-12-30"))).isEqualTo(dates("2026-12-28", "2027-01-03"));
        assertThat(new BudgetPeriod(Kind.WEEK, 5).on(day("2026-12-30"))).isEqualTo(dates("2026-12-25", "2026-12-31"));
        assertThat(new BudgetPeriod(Kind.WEEK, 3).on(day("2026-12-30"))).isEqualTo(dates("2026-12-30", "2027-01-05"));
    }

    @Test
    void new_throwsException_whenThereIsNoSuchDay() {
        assertThatThrownBy(() -> new BudgetPeriod(Kind.WEEK, 8)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BudgetPeriod(Kind.MONTH, 32)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BudgetPeriod(Kind.MONTH, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    private static LocalDate day(String day) {
        return LocalDate.parse(day);
    }

    private static BudgetPeriod.Dates dates(String from, String to) {
        return new BudgetPeriod.Dates(day(from), day(to));
    }
}

package com.trackit.investmentservice.bonds;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * One savings bond of 100 zł bought on one day, by the formulas in its letter of issue. Checked against the interest in
 * the Ministry of Finance's file for every series that's finished. terms is null until the ministry's file has the series.
 */
public record TreasuryBond(BondKind kind, LocalDate boughtOn, BondSeries terms) {

    public static final BigDecimal NOMINAL = new BigDecimal("100");

    private static final BigDecimal BELKA = new BigDecimal("0.19");
    private static final int SCALE = 20;

    public LocalDate maturesOn() {
        return startOf(kind.periods());
    }

    //Counted from the day it was bought, so one bought on the 31st gets the 31st again after a shorter month
    public LocalDate startOf(int period) {
        return boughtOn.plusMonths((long) period * kind.periodMonths());
    }

    //Which period a day is in, from 0. The last one from the day it's due.
    public int periodOn(LocalDate date) {
        int period = 0;
        while (period + 1 < kind.periods() && !date.isBefore(startOf(period + 1))) period++;
        return period;
    }

    //For a whole year. Null when it isn't known yet.
    public BigDecimal rate(int period) {
        if (terms == null) return null;
        //Three-year bonds have one rate for all their years
        int known = kind.basedOn() == BondKind.BasedOn.FIXED ? 0 : period;
        return known < terms.rates().size() ? terms.rates().get(known) : null;
    }

    //With the interest earned until that day and not paid yet. Empty before it was bought, or while a rate isn't known.
    //On the first day of a period nothing is earned in it yet, so its rate isn't needed.
    public Optional<BigDecimal> worthOn(LocalDate date) {
        if (date.isBefore(boughtOn)) return Optional.empty();
        BigDecimal worth = NOMINAL;
        for (int period = 0; period < kind.periods(); period++) {
            LocalDate start = startOf(period);
            LocalDate next = startOf(period + 1);
            boolean over = !date.isBefore(next);
            if (over && kind.paysOut()) continue;
            if (date.equals(start)) break;

            BigDecimal earned = earnedIn(period);
            if (earned == null) return Optional.empty();
            if (!over) {
                BigDecimal days = BigDecimal.valueOf(ChronoUnit.DAYS.between(start, date));
                earned = earned.multiply(days)
                        .divide(BigDecimal.valueOf(ChronoUnit.DAYS.between(start, next)), SCALE, RoundingMode.HALF_UP);
            }
            worth = worth.multiply(BigDecimal.ONE.add(earned));
            if (!over) break;
        }
        return Optional.of(money(worth));
    }

    //The newest one known until that day, for while the next rate isn't published
    public Optional<BigDecimal> lastWorth(LocalDate date) {
        Optional<BigDecimal> worth = worthOn(date);
        for (int period = periodOn(date); worth.isEmpty() && period >= 0; period--) worth = worthOn(startOf(period));
        return worth;
    }

    //Paid out for one bond at the end of a period. Null while its rate isn't known.
    BigDecimal interestOf(int period) {
        BigDecimal earned = earnedIn(period);
        return earned == null ? null : money(NOMINAL.multiply(earned));
    }

    //Taken off one bond that's given back on a day before it's due. Never more than it earned, except for bonds that
    //already paid some interest out: those can give back less than 100 zł.
    public Optional<BigDecimal> feeOn(LocalDate date) {
        return worthOn(date).map(worth -> {
            BigDecimal earned = worth.subtract(NOMINAL);
            //Three-month bonds given back early earn nothing
            if (kind == BondKind.OTS) return earned;
            BigDecimal fee = kind.feeOf(boughtOn);
            return kind.paysOut() && !date.isBefore(startOf(1)) ? fee : fee.min(earned);
        });
    }

    //From 7 days after it was bought until 20 days before it's due
    public boolean canBeRedeemedOn(LocalDate date) {
        return !date.isBefore(boughtOn.plusDays(7)) && !date.isAfter(maturesOn().minusDays(20));
    }

    //19%, taken before the money is paid out. Always rounded up to the grosz (art. 63 of the tax ordinance).
    public static BigDecimal taxOn(BigDecimal income) {
        return income.max(BigDecimal.ZERO).multiply(BELKA).setScale(2, RoundingMode.CEILING);
    }

    //As a part of what the bond was worth when the period began. Null while the rate isn't known.
    private BigDecimal earnedIn(int period) {
        if (kind == BondKind.OTS) {
            return terms == null || terms.interest() == null ? null
                    : terms.interest().divide(NOMINAL, SCALE, RoundingMode.HALF_UP);
        }
        BigDecimal rate = rate(period);
        return rate == null ? null : rate.multiply(BigDecimal.valueOf(kind.periodMonths()))
                .divide(BigDecimal.valueOf(12), SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}

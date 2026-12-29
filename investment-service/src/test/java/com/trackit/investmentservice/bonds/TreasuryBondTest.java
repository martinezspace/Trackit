package com.trackit.investmentservice.bonds;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

//Rates and interest of real series, from the Ministry of Finance's file
class TreasuryBondTest {

    @Test
    void worthOn_isWhatTheMinistryPaid_forFinishedSeries() {
        //EDO1014 brought 84.08 zł, TOS1225 21.99 zł and OTS1226 0.50 zł
        assertThat(bond(BondKind.EDO, "2004-10-31", "0.071", "0.051", "0.051", "0.05", "0.083", "0.072", "0.055", "0.078",
                "0.073", "0.046").worthOn(day("2014-10-31"))).contains(zl("184.08"));
        assertThat(bond(BondKind.TOS, "2022-12-05", "0.0685").worthOn(day("2025-12-05"))).contains(zl("121.99"));
        assertThat(threeMonths("2026-09-10").worthOn(day("2026-12-10"))).contains(zl("100.50"));
    }

    @Test
    void worthOn_growsByTheDay_andNotBeforeItWasBought() {
        TreasuryBond bond = bond(BondKind.EDO, "2026-12-01", "0.0535");

        assertThat(bond.worthOn(day("2026-11-30"))).isEmpty();
        assertThat(bond.worthOn(day("2026-12-01"))).contains(zl("100.00"));
        //73 of 365 days
        assertThat(bond.worthOn(day("2027-02-12"))).contains(zl("101.07"));
        //Next year's rate isn't known, but that day it doesn't matter yet
        assertThat(bond.worthOn(day("2027-12-01"))).contains(zl("105.35"));
        assertThat(bond.worthOn(day("2027-12-02"))).isEmpty();
        assertThat(bond.lastWorth(day("2027-12-09"))).contains(zl("105.35"));
    }

    @Test
    void worthOn_startsAgainFrom100_afterInterestIsPaidOut() {
        TreasuryBond bond = bond(BondKind.COI, "2025-12-10", "0.05", "0.05");

        assertThat(bond.worthOn(day("2026-12-09"))).contains(zl("104.99"));
        assertThat(bond.worthOn(day("2026-12-10"))).contains(zl("100.00"));
        assertThat(bond.interestOf(0)).isEqualByComparingTo("5.00");
        assertThat(bond.interestOf(2)).isNull();
        //Interest that was paid doesn't count twice while the next rate isn't known
        assertThat(bond.lastWorth(day("2027-12-20"))).contains(zl("100.00"));
    }

    @Test
    void interestOf_isATwelfthOfTheYear_forMonthlyBonds() {
        //ROR0125
        TreasuryBond bond = bond(BondKind.ROR, "2024-01-31", "0.0615", "0.0575");

        assertThat(bond.interestOf(0)).isEqualByComparingTo("0.51");
        assertThat(bond.interestOf(1)).isEqualByComparingTo("0.48");
        assertThat(bond.startOf(1)).isEqualTo("2024-02-29");
        assertThat(bond.startOf(2)).isEqualTo("2024-03-31");
    }

    @Test
    void feeOn_isNeverMoreThanWhatItEarned_whenInterestIsPaidAtTheEnd() {
        TreasuryBond bond = bond(BondKind.EDO, "2026-01-01", "0.0535");

        assertThat(bond.feeOn(day("2026-03-15"))).contains(zl("1.07"));
        assertThat(bond.feeOn(day("2026-12-31"))).contains(zl("3.00"));
        assertThat(bond(BondKind.EDO, "2024-08-31", "0.068").feeOn(day("2025-08-01"))).contains(zl("2.00"));
    }

    @Test
    void feeOn_isTheWholeFee_afterTheFirstInterestWasPaidOut() {
        TreasuryBond bond = bond(BondKind.COI, "2025-12-10", "0.05", "0.05");

        assertThat(bond.feeOn(day("2025-12-24"))).contains(zl("0.19"));
        assertThat(bond.feeOn(day("2026-12-20"))).contains(zl("2.00"));
    }

    @Test
    void feeOn_takesAllTheInterest_ofThreeMonthBonds() {
        TreasuryBond bond = threeMonths("2026-09-10");

        assertThat(bond.worthOn(day("2026-11-10"))).contains(zl("100.34"));
        assertThat(bond.feeOn(day("2026-11-10"))).contains(zl("0.34"));
    }

    @Test
    void worthOn_isUnknown_withoutTheMinistrysFigures() {
        TreasuryBond bond = new TreasuryBond(BondKind.EDO, day("2027-01-04"), null);

        assertThat(bond.worthOn(day("2027-01-05"))).isEmpty();
        assertThat(bond.lastWorth(day("2027-01-05"))).contains(zl("100.00"));
        assertThat(bond.feeOn(day("2027-01-05"))).isEmpty();
        assertThat(bond.rate(0)).isNull();
        assertThat(bond.maturesOn()).isEqualTo("2037-01-04");
    }

    @Test
    void taxOn_isRoundedUp_andNothingOnALoss() {
        assertThat(TreasuryBond.taxOn(zl("5.01"))).isEqualByComparingTo("0.96");
        assertThat(TreasuryBond.taxOn(zl("5.00"))).isEqualByComparingTo("0.95");
        assertThat(TreasuryBond.taxOn(zl("-2.00"))).isEqualByComparingTo("0");
    }

    @Test
    void seriesSoldIn_namesTheMonthItIsDue() {
        assertThat(Arrays.stream(BondKind.values()).map(kind -> kind.seriesSoldIn(YearMonth.of(2026, 12)))).containsExactly(
                "OTS0327", "ROR1227", "DOR1228", "TOS1229", "COI1230", "ROS1232", "EDO1236", "ROD1238");
        assertThat(BondKind.of("EDO1236")).contains(BondKind.EDO);
        assertThat(BondKind.of("XYZ1236")).isEmpty();
    }

    private static TreasuryBond bond(BondKind kind, String boughtOn, String... rates) {
        return new TreasuryBond(kind, day(boughtOn), new BondSeries("series", null, null, null, null,
                Arrays.stream(rates).map(BigDecimal::new).toList()));
    }

    private static TreasuryBond threeMonths(String boughtOn) {
        return new TreasuryBond(BondKind.OTS, day(boughtOn),
                new BondSeries("series", null, null, zl("0.50"), null, List.of(new BigDecimal("0.02"))));
    }

    private static LocalDate day(String date) {
        return LocalDate.parse(date);
    }

    private static BigDecimal zl(String amount) {
        return new BigDecimal(amount);
    }
}

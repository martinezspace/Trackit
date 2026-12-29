package com.trackit.investmentservice.bonds;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Optional;

//The savings bonds the treasury sells every month, from the shortest. Older ones (DOS, TOZ, KOS) are all paid back by now.
public enum BondKind {

    OTS(3, 3, false, BasedOn.FIXED, "0", "0"),
    ROR(12, 1, true, BasedOn.REFERENCE_RATE, "0.50", "0.50"),
    DOR(24, 1, true, BasedOn.REFERENCE_RATE, "0.70", "0.70"),
    TOS(36, 12, false, BasedOn.FIXED, "0.70", "1.00"),
    COI(48, 12, true, BasedOn.INFLATION, "0.70", "2.00"),
    ROS(72, 12, false, BasedOn.INFLATION, "0.70", "2.00"),
    EDO(120, 12, false, BasedOn.INFLATION, "2.00", "3.00"),
    ROD(144, 12, false, BasedOn.INFLATION, "2.00", "3.00");

    //What the interest follows after the first period
    public enum BasedOn { FIXED, REFERENCE_RATE, INFLATION }

    private static final DateTimeFormatter DUE = DateTimeFormatter.ofPattern("MMyy");
    private static final YearMonth NEWER_FEES = YearMonth.of(2024, 9);

    private final int months;
    private final int periodMonths;
    private final boolean paysOut;
    private final BasedOn basedOn;
    private final BigDecimal earlierFee;
    private final BigDecimal fee;

    BondKind(int months, int periodMonths, boolean paysOut, BasedOn basedOn, String earlierFee, String fee) {
        this.months = months;
        this.periodMonths = periodMonths;
        this.paysOut = paysOut;
        this.basedOn = basedOn;
        this.earlierFee = new BigDecimal(earlierFee);
        this.fee = new BigDecimal(fee);
    }

    public int months() {
        return months;
    }

    int periodMonths() {
        return periodMonths;
    }

    int periods() {
        return months / periodMonths;
    }

    //Interest is paid after each period. Otherwise it's added to the value and paid with the bond.
    public boolean paysOut() {
        return paysOut;
    }

    public BasedOn basedOn() {
        return basedOn;
    }

    //The most that's taken off one bond for giving it back early. From the letters of issue, they went up in September 2024.
    BigDecimal feeOf(LocalDate boughtOn) {
        return YearMonth.from(boughtOn).isBefore(NEWER_FEES) ? earlierFee : fee;
    }

    //EDO sold in December 2026 is EDO1236
    public String seriesSoldIn(YearMonth month) {
        return name() + month.plusMonths(months).format(DUE);
    }

    public static Optional<BondKind> of(String series) {
        return Arrays.stream(values()).filter(kind -> series.matches(kind.name() + "\\d{4}")).findFirst();
    }
}

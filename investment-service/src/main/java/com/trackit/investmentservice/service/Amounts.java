package com.trackit.investmentservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.function.Function;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;

//Adding up and writing amounts that can be null, which means unknown
final class Amounts {

    private Amounts() {}

    //One unknown amount makes the whole sum unknown
    static <T> BigDecimal sum(List<T> items, Function<T, BigDecimal> amount) {
        BigDecimal sum = BigDecimal.ZERO;
        for (T item : items) sum = addUnlessUnknown(sum, amount.apply(item));
        return sum;
    }

    static BigDecimal minus(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? null : a.subtract(b);
    }

    static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    static String plain(BigDecimal amount) {
        return amount.signum() == 0 ? "0" : amount.stripTrailingZeros().toPlainString();
    }

    static String plainOrNull(BigDecimal amount) {
        return amount == null ? null : plain(amount);
    }

    //12.34 for 12.34%. A share of next to nothing would be a huge number that says nothing.
    static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        if (part == null || whole == null || whole.compareTo(BigDecimal.ONE) < 0) return null;
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 2, RoundingMode.HALF_UP);
    }
}

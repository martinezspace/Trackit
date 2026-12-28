package com.trackit.investmentservice.csv;

import java.math.BigDecimal;
import java.util.List;

/**
 * Numbers in files that write them the way the user's language does: "1,234.5" in one is "1.234,5" in another. Only
 * something like "1,234" can be read both ways. For a trade the amount tells which is right.
 */
final class LocalNumbers {

    record Trade(BigDecimal quantity, BigDecimal price) {
    }

    //A price that's off by more isn't rounding or a fee. It's something else, such as a bond's price in percent.
    private static final BigDecimal MOST_OFF = new BigDecimal("0.2");
    private static final BigDecimal ALWAYS_FINE = new BigDecimal("5");

    private LocalNumbers() {
    }

    //Money has two decimals, so three digits at the end are thousands
    static BigDecimal money(String text) {
        List<BigDecimal> readings = readings(text);
        return readings.getLast();
    }

    /** The quantity and price that give the amount. A price in pence is turned into pounds first. */
    static Trade trade(String quantity, String price, boolean inPence, BigDecimal amount) {
        Trade closest = null;
        BigDecimal smallest = null;
        for (BigDecimal shares : readings(quantity)) {
            for (BigDecimal each : readings(price)) {
                BigDecimal perShare = inPence ? each.movePointLeft(2) : each;
                BigDecimal off = shares.multiply(perShare).subtract(amount.abs()).abs();
                if (smallest == null || off.compareTo(smallest) < 0) {
                    smallest = off;
                    closest = new Trade(shares, perShare);
                }
            }
        }
        if (smallest.compareTo(ALWAYS_FINE) > 0 && smallest.compareTo(amount.abs().multiply(MOST_OFF)) > 0) {
            throw RowException.failed("The quantity and price don't give the amount");
        }
        return closest;
    }

    //With a decimal mark first, then with a thousands mark, when both are possible
    private static List<BigDecimal> readings(String text) {
        String plain = text.replaceAll("[^\\d.,\\-\u2212]", "").replace('\u2212', '-');
        int last = Math.max(plain.lastIndexOf(','), plain.lastIndexOf('.'));
        if (last < 0) return List.of(number(plain));
        char mark = plain.charAt(last);
        String whole = plain.substring(0, last);
        BigDecimal thousands = number(plain.replaceAll("[.,]", ""));
        //The same mark twice can only group thousands
        if (whole.indexOf(mark) >= 0) return List.of(thousands);
        BigDecimal decimal = number(whole.replaceAll("[.,]", "") + "." + plain.substring(last + 1));
        boolean both = plain.length() - last == 4 && whole.matches("-?[1-9]\\d{0,2}");
        return both ? List.of(decimal, thousands) : List.of(decimal);
    }

    private static BigDecimal number(String text) {
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            throw RowException.failed("An amount isn't a number");
        }
    }
}

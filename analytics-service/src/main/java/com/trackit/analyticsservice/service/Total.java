package com.trackit.analyticsservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

// A sum that becomes unknown as soon as one of its amounts is
class Total {

    private BigDecimal sum = BigDecimal.ZERO;

    void add(BigDecimal amount) {
        sum = sum == null || amount == null ? null : sum.add(amount);
    }

    // Null when unknown
    BigDecimal rounded() {
        return sum == null ? null : sum.setScale(2, RoundingMode.HALF_UP);
    }

    static String text(BigDecimal amount) {
        return amount == null ? null : amount.toPlainString();
    }

    String text() {
        return text(rounded());
    }
}

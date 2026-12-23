package com.trackit.bankaccountservice.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Tells whether the bank and a statement file mean the same payment. They describe it in different words, so only its
 * day, amount and direction are compared, and one of each is matched with one of the other.
 */
public final class SamePayment {

    private SamePayment() {
    }

    public static String key(LocalDate day, BigDecimal amount, TransactionDirection direction) {
        return day + "|" + amount.stripTrailingZeros().toPlainString() + "|" + direction;
    }

    public static String key(Transaction transaction) {
        return key(transaction.getBookingDate(), transaction.getAmount(), transaction.getDirection());
    }
}

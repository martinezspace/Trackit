package com.trackit.bankaccountservice.statement;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One transaction as the statement gives it.
 *
 * @param amount       negative when money left the account
 * @param madeOn       when it happened, such as the day of a card payment. Null when the bank doesn't say.
 * @param balanceAfter the account's balance right after it, null when the statement has none
 */
public record StatementRow(int rowNumber, LocalDate bookedOn, LocalDate madeOn, String description, String counterparty,
                           String counterpartyAccount, BigDecimal amount, BigDecimal balanceAfter) {
}

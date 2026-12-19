package com.trackit.bankaccountservice.statement;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Whether a statement's balances follow from its amounts. Each row has to start from the balance another row ended
 * with. Banks don't always list a day's rows in the order they were posted, so it isn't checked row by row.
 * The oldest row starts from a balance before the file, so it can't be checked.
 */
public final class BalanceCheck {

    private BalanceCheck() {
    }

    /**
     * The rows whose balance doesn't follow, or empty when the balance column isn't a running balance at all,
     * as on some card accounts: then fewer than half the rows fit.
     *
     * @param rows oldest first
     */
    public static Optional<Set<Integer>> mismatched(List<StatementRow> rows) {
        if (rows.isEmpty() || rows.stream().anyMatch(row -> row.balanceAfter() == null)) return Optional.empty();
        Map<BigDecimal, Integer> endings = new HashMap<>();
        rows.forEach(row -> endings.merge(row.balanceAfter().stripTrailingZeros(), 1, Integer::sum));

        Set<Integer> mismatched = rows.subList(1, rows.size()).stream()
                .filter(row -> !endings.containsKey(row.balanceAfter().subtract(row.amount()).stripTrailingZeros()))
                .map(StatementRow::rowNumber)
                .collect(Collectors.toSet());
        if (rows.size() > 2 && mismatched.size() * 2 > rows.size() - 1) return Optional.empty();
        return Optional.of(mismatched);
    }

    /**
     * Whether it's a credit card's statement: Erste repeats one number, the card's limit, as every row's balance.
     * An ordinary account's balance changes with each payment.
     */
    public static boolean looksLikeCard(List<StatementRow> rows) {
        if (rows.size() < 3 || rows.stream().anyMatch(row -> row.balanceAfter() == null)) return false;
        BigDecimal first = rows.getFirst().balanceAfter();
        return rows.stream().allMatch(row -> row.balanceAfter().compareTo(first) == 0)
                && rows.stream().anyMatch(row -> row.amount().signum() != 0);
    }
}

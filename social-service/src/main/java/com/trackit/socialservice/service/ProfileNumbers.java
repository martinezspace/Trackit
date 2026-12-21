package com.trackit.socialservice.service;

import com.trackit.socialservice.dto.HoldingShareResponseDTO;
import com.trackit.socialservice.dto.client.BankBalancesDTO;
import com.trackit.socialservice.dto.client.BankSummaryDTO;
import com.trackit.socialservice.dto.client.PortfolioDTO;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The numbers on a profile, worked out exactly as the web app works out the user's own (features/profile/numbers.ts,
 * lib/savings.ts and lib/netWorth.ts), so that a follower sees what the owner sees. Change them together.
 * One unknown amount makes the result unknown (null), never 0.
 */
final class ProfileNumbers {

    private static final MathContext PRECISE = MathContext.DECIMAL64;

    private ProfileNumbers() {
    }

    record Savings(BigDecimal saved, BigDecimal rate) {
        static final Savings UNKNOWN = new Savings(null, null);
    }

    record NetWorth(BigDecimal value, BigDecimal growthPct) {
        static final NetWorth UNKNOWN = new NetWorth(null, null);
    }

    //The days the investments cover, else what was asked for, else today, as the Profile does
    static LocalDate firstDay(PortfolioDTO portfolio, LocalDate from, LocalDate today) {
        if (portfolio != null && !portfolio.days().isEmpty()) return portfolio.days().getFirst().date();
        return from != null ? from : today;
    }

    static LocalDate lastDay(PortfolioDTO portfolio, LocalDate to, LocalDate today) {
        if (portfolio != null && !portfolio.days().isEmpty()) return portfolio.days().getLast().date();
        return to != null ? to : today;
    }

    //Income less spending. Without bank accounts it's unknown, not 0.
    static Savings savings(BankSummaryDTO summary) {
        if (summary == null || summary.accounts().isEmpty()) return Savings.UNKNOWN;
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal spent = BigDecimal.ZERO;
        for (BankSummaryDTO.Flow flow : summary.flows()) {
            if ("INCOME".equals(flow.kind())) income = add(income, flow.amount());
            else if ("SPENDING".equals(flow.kind())) spent = add(spent, flow.amount());
        }
        BigDecimal saved = income == null || spent == null ? null : income.subtract(spent);
        BigDecimal rate = saved == null || income.signum() <= 0 ? null : saved.divide(income, PRECISE);
        return new Savings(saved, rate);
    }

    /**
     * Investments and bank balances together, and how much they grew with what was put in, in percent. Money in banks
     * earns nothing here, so it counts as put in. When more came in than there was at the start, a share of the start
     * says nothing, so the growth is unknown.
     */
    static NetWorth netWorth(PortfolioDTO portfolio, BankBalancesDTO balances) {
        if (portfolio == null || balances == null) return NetWorth.UNKNOWN;
        PortfolioDTO.PerformanceDTO performance = portfolio.performance();
        BigDecimal value = performance.value();
        BigDecimal banks = BigDecimal.ZERO;
        if (!balances.days().isEmpty()) {
            Map<LocalDate, BigDecimal> balanceOn = new LinkedHashMap<>();
            balances.days().forEach(day -> balanceOn.put(day.date(), day.balance()));
            LocalDate first = portfolio.days().isEmpty() ? balances.days().getFirst().date()
                    : portfolio.days().getFirst().date();
            LocalDate last = portfolio.days().isEmpty() ? balances.days().getLast().date()
                    : portfolio.days().getLast().date();
            BigDecimal start = balanceOn.get(first);
            BigDecimal end = balanceOn.get(last);
            value = value == null || end == null ? null : value.add(end);
            banks = start == null || end == null ? null : end.subtract(start);
        }
        if (value == null || performance.putIn() == null || performance.earned() == null || banks == null) {
            return new NetWorth(value, null);
        }
        BigDecimal change = performance.putIn().add(performance.earned()).add(banks);
        BigDecimal before = value.subtract(change);
        boolean comparable = before.signum() > 0 && performance.putIn().abs().compareTo(before) <= 0;
        return new NetWorth(value, comparable
                ? change.divide(before, PRECISE).multiply(BigDecimal.valueOf(100)) : null);
    }

    /**
     * Each instrument, and the cash, as a share of what the accounts hold, the same instrument in different accounts
     * together. Biggest first.
     */
    static List<HoldingShareResponseDTO> holdings(List<PortfolioDTO.Account> accounts) {
        Map<String, BigDecimal> values = new LinkedHashMap<>();
        Map<String, PortfolioDTO.Holding> held = new LinkedHashMap<>();
        accounts.stream().flatMap(account -> account.holdings().stream())
                .filter(holding -> holding.performance().value() != null)
                .forEach(holding -> {
                    values.merge(holding.instrumentId(), holding.performance().value(), BigDecimal::add);
                    held.putIfAbsent(holding.instrumentId(), holding);
                });
        BigDecimal cash = accounts.stream().map(PortfolioDTO.Account::cash).filter(Objects::nonNull)
                .filter(amount -> amount.signum() > 0).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (cash.signum() > 0) values.put(null, cash);
        BigDecimal total = values.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() <= 0) return List.of();
        return values.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue(Comparator.reverseOrder()))
                .map(entry -> {
                    PortfolioDTO.Holding holding = held.get(entry.getKey());
                    return new HoldingShareResponseDTO(entry.getKey(), holding == null ? "" : holding.name(),
                            holding == null ? null : holding.ticker(),
                            rounded(entry.getValue().divide(total, PRECISE), 3));
                })
                .toList();
    }

    static String rounded(BigDecimal value, int decimals) {
        return value == null ? null : value.setScale(decimals, RoundingMode.HALF_UP).toPlainString();
    }

    private static BigDecimal add(BigDecimal sum, BigDecimal amount) {
        return sum == null || amount == null ? null : sum.add(amount);
    }

}

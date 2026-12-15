package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.dto.response.MonthlyInvestmentsResponseDTO;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.AccountSummary;
import com.trackit.analyticsservice.model.FxRates;
import com.trackit.analyticsservice.model.InvestmentFlow;
import com.trackit.analyticsservice.repository.InvestmentFlowRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

// What was paid in, earned and charged on investment accounts, per month
@Service
@RequiredArgsConstructor
public class InvestmentFlowService {

    private final AccountSelector accountSelector;
    private final InvestmentFlowRepository investmentFlowRepository;
    private final RateLoader rateLoader;

    // from and to can be null: since the first transaction, and until the newest one
    @Transactional(readOnly = true)
    public MonthlyInvestmentsResponseDTO getMonths(UUID userId, YearMonth from, YearMonth to, String currency,
                                                   Set<UUID> accountIds) {
        MonthRange range = new MonthRange(from, to);
        List<AccountSummary> accounts = accountSelector.select(userId, accountIds, AccountSource.INVESTMENT);
        Map<UUID, String> currencies = accounts.stream().collect(Collectors.toMap(
                summary -> summary.account().id(), summary -> summary.account().currency()));
        FxRates rates = rateLoader.load(currency, currencies.values().stream());
        List<InvestmentFlow> flows = investmentFlowRepository.find(currencies.keySet()).stream()
                .filter(flow -> range.contains(flow.date()))
                .toList();

        MonthlyInvestmentsResponseDTO response = new MonthlyInvestmentsResponseDTO();
        response.setCurrency(currency);
        response.setAccounts(AccountSelector.toResponseDTOs(accounts));
        response.setMonths(MonthRange.covering(flows.stream().map(InvestmentFlow::date)).stream()
                .map(month -> {
                    List<InvestmentFlow> inMonth = flows.stream()
                            .filter(flow -> YearMonth.from(flow.date()).equals(month)).toList();
                    return toMonth(month, amount -> sum(inMonth, amount, currencies, currency, rates));
                })
                .toList());
        return response;
    }

    private static MonthlyInvestmentsResponseDTO.MonthDTO toMonth(
            YearMonth month, Function<Function<InvestmentFlow, BigDecimal>, BigDecimal> sum) {
        BigDecimal deposits = sum.apply(InvestmentFlow::deposits);
        BigDecimal withdrawals = sum.apply(InvestmentFlow::withdrawals);

        MonthlyInvestmentsResponseDTO.MonthDTO response = new MonthlyInvestmentsResponseDTO.MonthDTO();
        response.setMonth(month.toString());
        response.setDeposits(Total.text(deposits));
        response.setWithdrawals(Total.text(withdrawals));
        response.setInvested(deposits == null || withdrawals == null ? null
                : Total.text(deposits.subtract(withdrawals)));
        response.setDividends(Total.text(sum.apply(InvestmentFlow::dividends)));
        response.setInterest(Total.text(sum.apply(InvestmentFlow::interest)));
        response.setFees(Total.text(sum.apply(InvestmentFlow::fees)));
        response.setTaxes(Total.text(sum.apply(InvestmentFlow::taxes)));
        response.setRealizedProfit(Total.text(sum.apply(InvestmentFlow::realizedProfit)));
        return response;
    }

    private static BigDecimal sum(List<InvestmentFlow> flows, Function<InvestmentFlow, BigDecimal> amount,
                                  Map<UUID, String> currencies, String currency, FxRates rates) {
        Total total = new Total();
        for (InvestmentFlow flow : flows) {
            BigDecimal value = amount.apply(flow);
            // Nothing to convert, so a missing rate doesn't matter
            if (value != null && value.signum() == 0) continue;
            total.add(value == null ? null
                    : rates.convert(value, currencies.get(flow.accountId()), currency, flow.date()));
        }
        return total.rounded();
    }
}

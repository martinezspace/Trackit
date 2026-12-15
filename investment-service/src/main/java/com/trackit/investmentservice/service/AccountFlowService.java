package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.AccountFlowResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.LotSaleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

//Money paid in and out, income, costs and realized profit, for every day on which there were any
@Service
@RequiredArgsConstructor
public class AccountFlowService {

    private final InvestmentAccountRepository accountRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final LotSaleRepository lotSaleRepository;
    private final FxRateService fxRateService;

    private static class Day {
        private BigDecimal deposits = BigDecimal.ZERO;
        private BigDecimal withdrawals = BigDecimal.ZERO;
        private BigDecimal dividends = BigDecimal.ZERO;
        private BigDecimal interest = BigDecimal.ZERO;
        private BigDecimal fees = BigDecimal.ZERO;
        private BigDecimal taxes = BigDecimal.ZERO;
        private BigDecimal realizedProfit = BigDecimal.ZERO;
    }

    @Transactional(readOnly = true)
    public List<AccountFlowResponseDTO> getFlows(UUID accountId, UUID userId) {
        InvestmentAccount account = accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account Not Found: " + accountId));
        List<InvestmentTransaction> transactions = transactionRepository.findByAccount_IdAndCancelledAtIsNull(accountId);
        FxRates rates = loadRates(account, transactions);

        TreeMap<LocalDate, Day> days = new TreeMap<>();
        for (InvestmentTransaction transaction : transactions) {
            if (isPlainTrade(transaction)) continue;
            add(days.computeIfAbsent(transaction.getTransactionDate(), date -> new Day()), transaction,
                    account.getCurrency(), rates);
        }
        for (LotSale sale : lotSaleRepository.findByAccount_Id(accountId)) {
            //Without a purchase there is no profit to speak of. Holdings show these as missing.
            if (sale.getLot() == null) continue;
            Day day = days.computeIfAbsent(sale.getSoldOn(), date -> new Day());
            day.realizedProfit = plus(day.realizedProfit, sale.getProfit());
        }
        return days.entrySet().stream()
                .map(day -> toResponseDTO(day.getKey(), day.getValue(), account.getCurrency()))
                .toList();
    }

    //Nothing to report, the money only changed into shares or back
    private static boolean isPlainTrade(InvestmentTransaction transaction) {
        return transaction.isTrade() && !transaction.isPaidDirectly()
                && isNothing(transaction.getFee()) && isNothing(transaction.getTax());
    }

    private static void add(Day day, InvestmentTransaction transaction, String currency, FxRates rates) {
        BigDecimal amount = convert(transaction.getAmount(), transaction.getCurrency(), currency, transaction, rates);
        BigDecimal fee = convert(transaction.getFee(), transaction.getCurrency(), currency, transaction, rates);
        BigDecimal tax = convert(transaction.getTax(), transaction.getTaxCurrency() != null
                ? transaction.getTaxCurrency() : transaction.getCurrency(), currency, transaction, rates);

        if (transaction.isDeposit()) day.deposits = plus(day.deposits, amount);
        if (transaction.isWithdrawal()) day.withdrawals = plus(day.withdrawals, amount);
        //The amount is what arrived on the account, so what was taken off first is added back
        if (transaction.getTransactionType() == TransactionType.DIVIDEND) {
            day.dividends = plus(day.dividends, plus(amount, plus(fee, tax)));
        }
        if (transaction.getTransactionType() == TransactionType.INTEREST) {
            day.interest = plus(day.interest, plus(amount, plus(fee, tax)));
        }
        day.fees = plus(day.fees, transaction.getTransactionType() == TransactionType.FEE ? plus(amount, fee) : fee);
        day.taxes = plus(day.taxes, transaction.getTransactionType() == TransactionType.TAX ? plus(amount, tax) : tax);
    }

    private static BigDecimal convert(BigDecimal amount, String from, String to, InvestmentTransaction transaction,
                                      FxRates rates) {
        if (isNothing(amount)) return BigDecimal.ZERO;
        return rates.convertTrade(amount, from, to, transaction.getTransactionDate()).orElse(null);
    }

    private FxRates loadRates(InvestmentAccount account, List<InvestmentTransaction> transactions) {
        Set<String> currencies = new HashSet<>();
        currencies.add(account.getCurrency());
        for (InvestmentTransaction transaction : transactions) {
            currencies.add(transaction.getCurrency());
            if (transaction.getTaxCurrency() != null) currencies.add(transaction.getTaxCurrency());
        }
        currencies.remove(FxRates.PLN);
        return fxRateService.load(currencies);
    }

    private static boolean isNothing(BigDecimal amount) {
        return amount == null || amount.signum() == 0;
    }

    private static BigDecimal plus(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? null : a.add(b);
    }

    private static AccountFlowResponseDTO toResponseDTO(LocalDate date, Day day, String currency) {
        AccountFlowResponseDTO response = new AccountFlowResponseDTO();
        response.setDate(date.toString());
        response.setCurrency(currency);
        response.setDeposits(money(day.deposits));
        response.setWithdrawals(money(day.withdrawals));
        response.setDividends(money(day.dividends));
        response.setInterest(money(day.interest));
        response.setFees(money(day.fees));
        response.setTaxes(money(day.taxes));
        response.setRealizedProfit(money(day.realizedProfit));
        return response;
    }

    private static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}

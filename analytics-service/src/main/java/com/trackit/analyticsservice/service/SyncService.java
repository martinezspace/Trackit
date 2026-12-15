package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.client.BankAccountServiceClient;
import com.trackit.analyticsservice.client.InvestmentServiceClient;
import com.trackit.analyticsservice.dto.client.bank.BankAccountDTO;
import com.trackit.analyticsservice.dto.client.bank.BankTransactionDTO;
import com.trackit.analyticsservice.dto.client.bank.DailyBalanceDTO;
import com.trackit.analyticsservice.dto.client.investment.DailyValueDTO;
import com.trackit.analyticsservice.dto.client.investment.HoldingDTO;
import com.trackit.analyticsservice.dto.client.investment.InvestmentAccountDTO;
import com.trackit.analyticsservice.dto.client.investment.InvestmentFlowDTO;
import com.trackit.analyticsservice.exception.SourceUnavailableException;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.Allocation;
import com.trackit.analyticsservice.model.CashflowEntry;
import com.trackit.analyticsservice.model.DailyValue;
import com.trackit.analyticsservice.model.FxRate;
import com.trackit.analyticsservice.model.InvestmentFlow;
import com.trackit.analyticsservice.repository.AccountRepository;
import com.trackit.analyticsservice.repository.FxRateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

// Copies everything the charts need from the other services
// A service that can't be reached leaves its earlier data untouched, so an outage never becomes a 0
@Slf4j
@Service
@RequiredArgsConstructor
public class SyncService {

    private final InvestmentServiceClient investmentClient;
    private final BankAccountServiceClient bankAccountClient;
    private final SnapshotStore snapshotStore;
    private final AccountRepository accountRepository;
    private final FxRateRepository fxRateRepository;

    public void sync(UUID userId) {
        List<String> failed = new ArrayList<>();
        refresh("investments", failed, () -> syncInvestments(userId));
        refresh("bank accounts", failed, () -> syncBankAccounts(userId));
        refresh("exchange rates", failed, () -> syncRates(userId));
        if (!failed.isEmpty()) {
            throw new SourceUnavailableException("Could not refresh: " + String.join(", ", failed)
                    + ". Earlier values were kept.");
        }
    }

    private void refresh(String name, List<String> failed, Runnable sync) {
        try {
            sync.run();
        } catch (RestClientException e) {
            log.warn("Could not refresh {}: {}", name, e.getMessage());
            failed.add(name);
        }
    }

    // Investments

    // Closed accounts too, because their history ends on the day they were closed
    private void syncInvestments(UUID userId) {
        List<Account> accounts = new ArrayList<>();
        List<DailyValue> values = new ArrayList<>();
        List<InvestmentFlow> flows = new ArrayList<>();
        List<Allocation> allocations = new ArrayList<>();
        for (InvestmentAccountDTO dto : investmentClient.getInvestmentAccounts(userId)) {
            UUID id = UUID.fromString(dto.getId());
            accounts.add(new Account(id, userId, AccountSource.INVESTMENT, dto.getAccountType(), dto.getDisplayName(),
                    dto.getCurrency(), !dto.isActive()));

            List<DailyValueDTO> days = investmentClient.getDailyValues(id, userId);
            days.forEach(day -> values.add(new DailyValue(id, date(day.getDate()), amount(day.getTotal()))));
            investmentClient.getFlows(id, userId).forEach(flow -> flows.add(toFlow(id, flow)));

            investmentClient.getHoldings(id, userId).stream()
                    .filter(holding -> amount(holding.getQuantity()).signum() != 0)
                    .forEach(holding -> allocations.add(toAllocation(id, holding)));
            if (!days.isEmpty()) {
                BigDecimal cash = amount(days.get(days.size() - 1).getCash());
                if (cash == null || cash.signum() != 0) allocations.add(Allocation.cash(id, dto.getCurrency(), cash));
            }
        }
        snapshotStore.replaceInvestments(userId, accounts, values, flows, allocations);
    }

    private static InvestmentFlow toFlow(UUID accountId, InvestmentFlowDTO dto) {
        return new InvestmentFlow(accountId, date(dto.getDate()), amount(dto.getDeposits()),
                amount(dto.getWithdrawals()), amount(dto.getDividends()), amount(dto.getInterest()),
                amount(dto.getFees()), amount(dto.getTaxes()), amount(dto.getRealizedProfit()));
    }

    private static Allocation toAllocation(UUID accountId, HoldingDTO dto) {
        return new Allocation(accountId, UUID.fromString(dto.getInstrumentId()), dto.getInstrumentName(),
                dto.getInstrumentType(), dto.getCountry(), dto.getPriceCurrency(), date(dto.getPriceDate()),
                amount(dto.getCurrentValue()));
    }

    // Bank accounts

    private void syncBankAccounts(UUID userId) {
        List<Account> accounts = new ArrayList<>();
        List<DailyValue> balances = new ArrayList<>();
        List<CashflowEntry> cashflow = new ArrayList<>();
        for (BankAccountDTO dto : bankAccountClient.getBankAccounts(userId)) {
            UUID id = UUID.fromString(dto.getId());
            accounts.add(new Account(id, userId, AccountSource.BANK, dto.getAccountType(), dto.getDisplayName(),
                    dto.getCurrency(), !dto.isActive()));
            for (DailyBalanceDTO day : bankAccountClient.getDailyBalances(id, userId)) {
                balances.add(new DailyValue(id, date(day.getDate()), amount(day.getBalance())));
            }
            cashflow.addAll(toCashflow(id, bankAccountClient.getTransactions(id, userId)));
        }
        snapshotStore.replaceBankAccounts(userId, accounts, balances, cashflow);
    }

    private record CashflowKey(String date, boolean income, String categoryId, String currency) {}

    private static List<CashflowEntry> toCashflow(UUID accountId, List<BankTransactionDTO> transactions) {
        Map<CashflowKey, List<BankTransactionDTO>> groups = transactions.stream().collect(Collectors.groupingBy(
                transaction -> new CashflowKey(transaction.getBookingDate(),
                        "INBOUND".equals(transaction.getDirection()), transaction.getCategoryId(),
                        transaction.getCurrency())));
        return groups.entrySet().stream().map(group -> {
            CashflowKey key = group.getKey();
            BankTransactionDTO any = group.getValue().get(0);
            return new CashflowEntry(accountId, date(key.date()), key.income(),
                    key.categoryId() == null ? null : UUID.fromString(key.categoryId()),
                    any.getCategoryName(), any.getCategoryColor(), key.currency(),
                    group.getValue().stream().map(transaction -> amount(transaction.getAmount()))
                            .reduce(BigDecimal.ZERO, BigDecimal::add),
                    group.getValue().size());
        }).toList();
    }

    // Exchange rates

    // Only the newest, unless this user's history starts before the rates do
    private void syncRates(UUID userId) {
        LocalDate needed = accountRepository.findFirstDate(userId).orElse(null);
        if (needed == null) return;
        boolean oldEnough = fxRateRepository.findFirstDate().filter(first -> !first.isAfter(needed)).isPresent();
        LocalDate since = oldEnough ? fxRateRepository.findLastDate().orElseThrow() : needed;
        fxRateRepository.saveNew(investmentClient.getFxRates(since).stream()
                .map(rate -> new FxRate(rate.getCurrency(), date(rate.getDate()), amount(rate.getPlnRate())))
                .toList());
    }

    private static BigDecimal amount(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    private static LocalDate date(String value) {
        return value == null ? null : LocalDate.parse(value);
    }
}

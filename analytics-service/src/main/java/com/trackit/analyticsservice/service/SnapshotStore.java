package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.Allocation;
import com.trackit.analyticsservice.model.CashflowEntry;
import com.trackit.analyticsservice.model.DailyValue;
import com.trackit.analyticsservice.model.InvestmentFlow;
import com.trackit.analyticsservice.repository.AccountRepository;
import com.trackit.analyticsservice.repository.AllocationRepository;
import com.trackit.analyticsservice.repository.CashflowRepository;
import com.trackit.analyticsservice.repository.DailyValueRepository;
import com.trackit.analyticsservice.repository.InvestmentFlowRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

// Saves everything fetched from one service in one database transaction, so all charts always agree.
// Kept apart from SyncService, which must not hold a transaction open while it waits for other services.
@Component
@RequiredArgsConstructor
public class SnapshotStore {

    private final AccountRepository accountRepository;
    private final DailyValueRepository dailyValueRepository;
    private final InvestmentFlowRepository investmentFlowRepository;
    private final AllocationRepository allocationRepository;
    private final CashflowRepository cashflowRepository;

    @Transactional
    public void replaceInvestments(UUID userId, List<Account> accounts, List<DailyValue> values,
                                   List<InvestmentFlow> flows, List<Allocation> allocations) {
        List<UUID> ids = replaceAccounts(userId, AccountSource.INVESTMENT, accounts);
        dailyValueRepository.replace(ids, values);
        investmentFlowRepository.replace(ids, flows);
        allocationRepository.replace(ids, allocations);
    }

    @Transactional
    public void replaceBankAccounts(UUID userId, List<Account> accounts, List<DailyValue> balances,
                                    List<CashflowEntry> cashflow) {
        List<UUID> ids = replaceAccounts(userId, AccountSource.BANK, accounts);
        dailyValueRepository.replace(ids, balances);
        cashflowRepository.replace(ids, cashflow);
    }

    private List<UUID> replaceAccounts(UUID userId, AccountSource source, List<Account> accounts) {
        accountRepository.lock(userId);
        accountRepository.replace(userId, source, accounts);
        return accounts.stream().map(Account::id).toList();
    }
}

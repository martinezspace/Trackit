package com.trackit.investmentservice.service;

import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.ImportStatus;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.repository.ImportBatchRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.LotSaleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

//Finds the accounts a page is about and works out their days
@Component
@RequiredArgsConstructor
class AccountHistoryLoader {

    private final InvestmentAccountRepository accountRepository;
    private final LotSaleRepository lotSaleRepository;
    private final ImportBatchRepository importBatchRepository;
    private final AccountHistoryService accountHistoryService;

    //No accounts means all of them, closed ones too. Part of the caller's database transaction.
    List<AccountHistory> load(UUID userId, Collection<UUID> accountIds, String currency) {
        return findAccounts(userId, accountIds).stream().map(account -> load(account, currency)).toList();
    }

    //Every account of one kind, closed ones too. Part of the caller's database transaction.
    List<AccountHistory> loadOfType(UUID userId, AccountType type, String currency) {
        return findAccounts(userId, null).stream().filter(account -> account.getAccountType() == type)
                .map(account -> load(account, currency)).toList();
    }

    //An import saves its rows one by one and works out lots at the end. In between they don't fit together.
    private AccountHistory load(InvestmentAccount account, String currency) {
        return new AccountHistory(account, accountHistoryService.calculate(account, currency),
                lotSaleRepository.findByAccount_Id(account.getId()),
                importBatchRepository.existsByAccount_IdAndStatusIn(
                        account.getId(), List.of(ImportStatus.PENDING, ImportStatus.PROCESSING)), currency);
    }

    private List<InvestmentAccount> findAccounts(UUID userId, Collection<UUID> accountIds) {
        //Closed ones too, because their past still counts
        List<InvestmentAccount> owned = accountRepository.findByUserId(userId).stream()
                .sorted(Comparator.comparing(InvestmentAccount::getCreatedAt)).toList();
        if (accountIds == null || accountIds.isEmpty()) return owned;

        Set<UUID> missing = new HashSet<>(accountIds);
        owned.forEach(account -> missing.remove(account.getId()));
        if (!missing.isEmpty()) throw new ResourceNotFoundException("Account Not Found: " + missing.iterator().next());
        return owned.stream().filter(account -> accountIds.contains(account.getId())).toList();
    }
}

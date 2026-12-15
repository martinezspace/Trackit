package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.client.BankAccountServiceClient;
import com.trackit.analyticsservice.client.InvestmentServiceClient;
import com.trackit.analyticsservice.dto.client.bank.BankAccountDTO;
import com.trackit.analyticsservice.dto.client.bank.DailyBalanceDTO;
import com.trackit.analyticsservice.dto.client.investment.DailyValueDTO;
import com.trackit.analyticsservice.dto.client.investment.InvestmentAccountDTO;
import com.trackit.analyticsservice.exception.SourceUnavailableException;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.DailyValue;
import com.trackit.analyticsservice.model.FxRate;
import com.trackit.analyticsservice.repository.AccountValueRepository;
import com.trackit.analyticsservice.repository.FxRateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Copies the daily value of every account from the other services
// A service that can't be reached leaves its earlier values untouched, so an outage never becomes a 0
@Slf4j
@Service
@RequiredArgsConstructor
public class DailyValueSyncService {

    private final InvestmentServiceClient investmentClient;
    private final BankAccountServiceClient bankAccountClient;
    private final AccountValueRepository accountValueRepository;
    private final FxRateRepository fxRateRepository;

    // Not one database transaction, because waiting for other services would keep it open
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

    // Closed accounts too, because their history ends on the day they were closed
    private void syncInvestments(UUID userId) {
        List<Account> accounts = new ArrayList<>();
        List<DailyValue> values = new ArrayList<>();
        for (InvestmentAccountDTO dto : investmentClient.getInvestmentAccounts(userId)) {
            UUID id = UUID.fromString(dto.getId());
            accounts.add(new Account(id, userId, AccountSource.INVESTMENT, dto.getAccountType(), dto.getDisplayName(),
                    dto.getCurrency(), !dto.isActive()));
            for (DailyValueDTO day : investmentClient.getDailyValues(id, userId)) {
                values.add(new DailyValue(id, LocalDate.parse(day.getDate()), amount(day.getTotal())));
            }
        }
        accountValueRepository.replace(userId, AccountSource.INVESTMENT, accounts, values);
    }

    private void syncBankAccounts(UUID userId) {
        List<Account> accounts = new ArrayList<>();
        List<DailyValue> values = new ArrayList<>();
        for (BankAccountDTO dto : bankAccountClient.getBankAccounts(userId)) {
            UUID id = UUID.fromString(dto.getId());
            accounts.add(new Account(id, userId, AccountSource.BANK, dto.getAccountType(), dto.getDisplayName(),
                    dto.getCurrency(), !dto.isActive()));
            for (DailyBalanceDTO day : bankAccountClient.getDailyBalances(id, userId)) {
                values.add(new DailyValue(id, LocalDate.parse(day.getDate()), amount(day.getBalance())));
            }
        }
        accountValueRepository.replace(userId, AccountSource.BANK, accounts, values);
    }

    // Only the newest rates, unless this user's history starts before the rates do
    private void syncRates(UUID userId) {
        LocalDate needed = accountValueRepository.findFirstDate(userId).orElse(null);
        if (needed == null) return;
        boolean oldEnough = fxRateRepository.findFirstDate().filter(first -> !first.isAfter(needed)).isPresent();
        LocalDate since = oldEnough ? fxRateRepository.findLastDate().orElseThrow() : needed;
        fxRateRepository.saveNew(investmentClient.getFxRates(since).stream()
                .map(rate -> new FxRate(rate.getCurrency(), LocalDate.parse(rate.getDate()),
                        new BigDecimal(rate.getPlnRate())))
                .toList());
    }

    private static BigDecimal amount(String value) {
        return value == null ? null : new BigDecimal(value);
    }
}

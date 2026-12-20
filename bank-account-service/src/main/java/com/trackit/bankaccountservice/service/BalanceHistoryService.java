package com.trackit.bankaccountservice.service;

import com.trackit.bankaccountservice.dto.DailyBalanceResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

//Banks only give the balance of today, so earlier ones are worked out backwards from the transactions
@Service
@RequiredArgsConstructor
public class BalanceHistoryService {

    private final BankAccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    //Every day from the first imported transaction until the day the bank gave the balance, oldest first
    //Empty when the bank never gave one
    @Transactional(readOnly = true)
    public List<DailyBalanceResponseDTO> getDailyBalances(UUID accountId, UUID userId) {
        BankAccount account = accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountId));
        return balances(account).entrySet().stream()
                .map(day -> toResponseDTO(day.getKey(), day.getValue(), account.getCurrency()))
                .toList();
    }

    //The balance at the end of each known day, in the account's currency, oldest first. Empty when it isn't known.
    @Transactional(readOnly = true)
    public java.util.SortedMap<LocalDate, BigDecimal> balances(BankAccount account) {
        java.util.SortedMap<LocalDate, BigDecimal> known = new java.util.TreeMap<>();
        if (account.getCurrentBalance() == null || account.getBalanceUpdatedAt() == null) return known;
        UUID accountId = account.getId();

        //The bank's balance doesn't include what the user typed in
        LocalDate last = account.getBalanceUpdatedAt().toLocalDate();
        Map<LocalDate, List<Transaction>> byDate = transactionRepository
                .findByAccount_IdAndManualFalseAndBookingDateLessThanEqual(accountId, last).stream()
                .collect(Collectors.groupingBy(Transaction::getBookingDate));
        LocalDate first = byDate.keySet().stream().min(LocalDate::compareTo).orElse(last);

        BigDecimal balance = account.getCurrentBalance();
        for (LocalDate date = last; !date.isBefore(first); date = date.minusDays(1)) {
            known.put(date, balance);

            List<Transaction> transactions = byDate.getOrDefault(date, List.of());
            //How much an amount in another currency changed the balance isn't known, so earlier days aren't either
            if (transactions.stream().anyMatch(t -> !t.getCurrency().equals(account.getCurrency()))) break;
            for (Transaction transaction : transactions) {
                balance = transaction.getDirection() == TransactionDirection.INBOUND
                        ? balance.subtract(transaction.getAmount())
                        : balance.add(transaction.getAmount());
            }
        }
        return known;
    }

    private static DailyBalanceResponseDTO toResponseDTO(LocalDate date, BigDecimal balance, String currency) {
        DailyBalanceResponseDTO response = new DailyBalanceResponseDTO();
        response.setDate(date.toString());
        response.setBalance(balance.toPlainString());
        response.setCurrency(currency);
        return response;
    }
}

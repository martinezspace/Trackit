package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.dto.BankBalancesResponseDTO;
import com.trackit.bankaccountservice.dto.BankBalancesResponseDTO.BalanceAccountResponseDTO;
import com.trackit.bankaccountservice.dto.BankBalancesResponseDTO.BalanceDayResponseDTO;
import com.trackit.bankaccountservice.dto.BankBalancesResponseDTO.DepositResponseDTO;
import com.trackit.bankaccountservice.fx.MainCurrency;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.service.BalanceHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.UUID;

//For net worth. An account counts from its first known day, keeps its last balance until today, and stops after it
//was closed. One whose balance the bank never gave, such as an Erste card, isn't counted, rather than counted as 0.
//Money on a fixed-term deposit left the account but is still the user's, so it counts until it comes back. Only for all
//accounts together: with chosen ones, as for a partner, it would show money that isn't on them.
@Service
@RequiredArgsConstructor
public class BankBalancesService {

    private final BankAccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final BalanceHistoryService balanceHistoryService;
    private final RatesClient ratesClient;
    private final Clock clock;

    //No accounts means all of them. Someone else's is as if it didn't exist.
    @Transactional(readOnly = true)
    public BankBalancesResponseDTO balances(UUID userId, Collection<UUID> accountIds, LocalDate from, LocalDate to,
                                            String currency) {
        String main = MainCurrency.of(currency);
        LocalDate today = LocalDate.now(clock);
        LocalDate last = to.isAfter(today) ? today : to;
        if (from.isAfter(last)) throw new IllegalArgumentException("The period ends before it starts");

        boolean all = accountIds == null || accountIds.isEmpty();
        List<BankAccount> accounts = accountRepository.findByUserId(userId).stream()
                .filter(account -> all || accountIds.contains(account.getId()))
                .toList();
        List<Deposits.Deposit> deposits = all
                ? Deposits.find(transactionRepository.findByUserId(userId), accounts) : List.of();
        Map<BankAccount, SortedMap<LocalDate, BigDecimal>> known = new LinkedHashMap<>();
        accounts.forEach(account -> known.put(account, balanceHistoryService.balances(account)));
        boolean converting = accounts.stream().anyMatch(account -> !account.getCurrency().equals(main))
                || deposits.stream().anyMatch(deposit -> !deposit.currency().equals(main));
        //A few days earlier, because a weekend's rate is the one before it
        Rates rates = converting ? ratesClient.since(from.minusDays(7)) : Rates.none();

        List<BalanceDayResponseDTO> days = new ArrayList<>();
        for (LocalDate date = from; !date.isAfter(last); date = date.plusDays(1)) {
            BigDecimal total = BigDecimal.ZERO;
            for (Map.Entry<BankAccount, SortedMap<LocalDate, BigDecimal>> entry : known.entrySet()) {
                BigDecimal balance = balanceOn(entry.getKey(), entry.getValue(), date);
                if (balance == null || balance.signum() == 0) continue;
                BigDecimal converted = rates.convertOn(balance, entry.getKey().getCurrency(), main, date).orElse(null);
                total = total == null || converted == null ? null : total.add(converted);
            }
            for (Deposits.Deposit deposit : deposits) {
                BigDecimal amount = deposit.amountOn(date);
                if (amount.signum() == 0) continue;
                BigDecimal converted = rates.convertOn(amount, deposit.currency(), main, date).orElse(null);
                total = total == null || converted == null ? null : total.add(converted);
            }
            BalanceDayResponseDTO day = new BalanceDayResponseDTO();
            day.setDate(date.toString());
            day.setBalance(money(total));
            days.add(day);
        }

        LocalDate end = last;
        BankBalancesResponseDTO response = new BankBalancesResponseDTO();
        response.setCurrency(main);
        response.setDays(days);
        response.setAccounts(known.entrySet().stream().map(entry -> {
            BalanceAccountResponseDTO account = new BalanceAccountResponseDTO();
            account.setAccountId(entry.getKey().getId().toString());
            account.setCounted(!entry.getValue().isEmpty());
            BigDecimal balance = balanceOn(entry.getKey(), entry.getValue(), end);
            account.setBalance(balance == null ? null
                    : money(rates.convertOn(balance, entry.getKey().getCurrency(), main, end).orElse(null)));
            return account;
        }).toList());
        response.setDeposits(deposits.stream().filter(deposit -> deposit.amountOn(end).signum() > 0).map(deposit -> {
            DepositResponseDTO open = new DepositResponseDTO();
            open.setTransactionId(deposit.opening().getId().toString());
            open.setOpenedOn(deposit.opening().getBookingDate().toString());
            open.setAmount(money(rates.convertOn(deposit.amountOn(end), deposit.currency(), main, end).orElse(null)));
            return open;
        }).toList());
        return response;
    }

    //Null when it doesn't count that day
    private static BigDecimal balanceOn(BankAccount account, SortedMap<LocalDate, BigDecimal> known, LocalDate date) {
        if (known.isEmpty() || date.isBefore(known.firstKey())) return null;
        if (account.getClosedOn() != null && date.isAfter(account.getClosedOn())) return null;
        return known.headMap(date.plusDays(1)).lastEntry().getValue();
    }

    private static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}

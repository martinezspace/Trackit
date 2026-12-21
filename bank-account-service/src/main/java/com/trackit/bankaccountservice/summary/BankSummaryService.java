package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO;
import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO.SummaryAccountResponseDTO;
import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO.SummaryFlowResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.fx.MainCurrency;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

//Income and spending of the chosen accounts per month and category, in the user's main currency.
//Worked out on request. Each amount is converted at the NBP rate of its day.
@Service
@RequiredArgsConstructor
public class BankSummaryService {


    private final BankAccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final RatesClient ratesClient;

    //No accounts means all of them, closed ones too, because their past still counts. withoutPersonal leaves out what
    //the user keeps from their partner.
    @Transactional(readOnly = true)
    public BankSummaryResponseDTO summary(UUID userId, Collection<UUID> accountIds, LocalDate from, LocalDate to,
                                          String currency, boolean withoutPersonal) {
        String main = MainCurrency.of(currency);
        if (from.isAfter(to)) throw new IllegalArgumentException("The period ends before it starts");
        List<BankAccount> accounts = chosen(userId, accountIds);

        boolean converting = accounts.stream().anyMatch(account -> !account.getCurrency().equals(main));
        //A few days earlier, because a weekend's rate is the one before it
        Rates rates = converting ? ratesClient.since(from.minusDays(7)) : Rates.none();

        BankSummaryResponseDTO response = new BankSummaryResponseDTO();
        response.setCurrency(main);
        response.setFrom(from.toString());
        response.setTo(to.toString());
        response.setAccounts(accounts.stream().map(account -> {
            SummaryAccountResponseDTO dto = new SummaryAccountResponseDTO();
            dto.setAccountId(account.getId().toString());
            dto.setBalance(money(account.getCurrentBalance() == null ? null
                    : rates.convertNow(account.getCurrentBalance(), account.getCurrency(), main).orElse(null)));
            return dto;
        }).toList());
        BigDecimal total = BigDecimal.ZERO;
        for (SummaryAccountResponseDTO account : response.getAccounts()) {
            total = total == null || account.getBalance() == null ? null : total.add(new BigDecimal(account.getBalance()));
        }
        response.setBalance(money(total));

        List<Transaction> transactions = accounts.isEmpty() ? List.of()
                : transactionRepository.findByAccount_IdInAndBookingDateBetween(
                                accounts.stream().map(BankAccount::getId).toList(), from, to).stream()
                        .filter(transaction -> !withoutPersonal || !transaction.isPersonal()).toList();
        response.setFlows(flows(transactions, rates, main));
        response.setFirstDate(accounts.isEmpty() ? null : transactionRepository
                .findFirstBookingDate(accounts.stream().map(BankAccount::getId).toList())
                .map(LocalDate::toString).orElse(null));
        return response;
    }

    private List<BankAccount> chosen(UUID userId, Collection<UUID> accountIds) {
        List<BankAccount> owned = accountRepository.findByUserId(userId);
        if (accountIds == null || accountIds.isEmpty()) return owned;
        Set<UUID> missing = new HashSet<>(accountIds);
        owned.forEach(account -> missing.remove(account.getId()));
        if (!missing.isEmpty()) throw new ResourceNotFoundException("Account not found: " + missing.iterator().next());
        return owned.stream().filter(account -> accountIds.contains(account.getId())).toList();
    }

    private record Key(YearMonth month, UUID categoryId, CategoryKind kind, TransactionDirection direction) {}

    private static List<SummaryFlowResponseDTO> flows(List<Transaction> transactions, Rates rates, String main) {
        Map<Key, List<BigDecimal>> grouped = new LinkedHashMap<>();
        transactions.stream()
                .sorted(Comparator.comparing(Transaction::getBookingDate))
                .forEach(transaction -> {
                    boolean inbound = transaction.getDirection() == TransactionDirection.INBOUND;
                    String code = transaction.getCategory() == null ? null : transaction.getCategory().getCode();
                    Key key = new Key(YearMonth.from(transaction.getBookingDate()),
                            transaction.getCategory() == null ? null : transaction.getCategory().getId(),
                            CategoryKind.of(code, inbound), transaction.getDirection());
                    grouped.computeIfAbsent(key, ignored -> new ArrayList<>())
                            .add(rates.convertOn(transaction.getAmount(), transaction.getCurrency(), main,
                                    transaction.getBookingDate()).orElse(null));
                });

        return grouped.entrySet().stream().map(entry -> {
            Key key = entry.getKey();
            SummaryFlowResponseDTO flow = new SummaryFlowResponseDTO();
            flow.setMonth(key.month().toString());
            flow.setCategoryId(key.categoryId() == null ? null : key.categoryId().toString());
            flow.setKind(key.kind().name());
            flow.setDirection(key.direction().name());
            //One unknown amount makes the total unknown
            flow.setAmount(money(entry.getValue().stream()
                    .reduce(BigDecimal.ZERO, (total, amount) -> total == null || amount == null ? null : total.add(amount))));
            flow.setCount(entry.getValue().size());
            return flow;
        }).toList();
    }

    private static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}

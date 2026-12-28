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
import com.trackit.bankaccountservice.model.Category;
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

        List<UUID> ids = accounts.stream().map(BankAccount::getId).toList();
        List<Transaction> transactions = accounts.isEmpty() ? List.of()
                : transactionRepository.findByAccount_IdInAndBookingDateBetween(ids, from, to).stream()
                        //What pays back an expense counts with it, below
                        .filter(transaction -> transaction.getRepaidExpense() == null)
                        .filter(transaction -> !withoutPersonal || !transaction.isPersonal()).toList();
        //Money back lowers the expense whichever account it came to and whenever, but a partner is only shown what
        //came to an account shared with them
        List<Transaction> repayments = accounts.isEmpty() ? List.of()
                : transactionRepository.findRepaymentsOf(ids, from, to).stream()
                        .filter(repayment -> repayment.getRepaidExpense() != null)
                        .filter(repayment -> !withoutPersonal || !repayment.isPersonal() && !repayment.getRepays().isPersonal()
                                && ids.contains(repayment.getAccount().getId())).toList();

        boolean converting = accounts.stream().anyMatch(account -> !account.getCurrency().equals(main))
                || repayments.stream().anyMatch(repayment -> !repayment.getCurrency().equals(main));
        LocalDate first = repayments.stream().map(Transaction::getBookingDate).filter(day -> day.isBefore(from))
                .min(Comparator.naturalOrder()).orElse(from);
        //A few days earlier, because a weekend's rate is the one before it
        Rates rates = converting ? ratesClient.since(first.minusDays(7)) : Rates.none();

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

        response.setFlows(flows(transactions, repayments, rates, main));
        response.setFirstDate(accounts.isEmpty() ? null : transactionRepository.findFirstBookingDate(ids)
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

    private record Key(YearMonth month, UUID categoryId, CategoryKind kind, TransactionDirection direction) {

        //The month and category of one transaction, which can differ from the money's own direction
        static Key of(Transaction transaction, TransactionDirection direction) {
            Category category = transaction.getCategory();
            return new Key(YearMonth.from(transaction.getBookingDate()), category == null ? null : category.getId(),
                    CategoryKind.of(category, transaction.getDirection() == TransactionDirection.INBOUND), direction);
        }
    }

    private static final class Sum {
        private BigDecimal amount = BigDecimal.ZERO;
        private int count;

        //One unknown amount makes the total unknown
        private void add(BigDecimal more) {
            amount = amount == null || more == null ? null : amount.add(more);
        }
    }

    private static List<SummaryFlowResponseDTO> flows(List<Transaction> transactions, List<Transaction> repayments,
                                                      Rates rates, String main) {
        Map<Key, Sum> sums = new LinkedHashMap<>();
        transactions.stream().sorted(Comparator.comparing(Transaction::getBookingDate)).forEach(transaction -> {
            Key key = Key.of(transaction, transaction.getDirection());
            Sum sum = sums.computeIfAbsent(key, ignored -> new Sum());
            boolean moneyBack = key.kind() == CategoryKind.SPENDING && key.direction() == TransactionDirection.INBOUND;
            sum.add(worth(transaction, moneyBack, rates, main));
            sum.count++;
        });
        repayments.forEach(repayment -> sums
                .computeIfAbsent(Key.of(repayment.getRepays(), TransactionDirection.INBOUND), ignored -> new Sum())
                .add(worth(repayment, true, rates, main)));
        countTheRestAsIncome(sums);

        return sums.entrySet().stream().map(entry -> {
            Key key = entry.getKey();
            SummaryFlowResponseDTO flow = new SummaryFlowResponseDTO();
            flow.setMonth(key.month().toString());
            flow.setCategoryId(key.categoryId() == null ? null : key.categoryId().toString());
            flow.setKind(key.kind().name());
            flow.setDirection(key.direction().name());
            flow.setAmount(money(entry.getValue().amount));
            flow.setCount(entry.getValue().count);
            return flow;
        }).toList();
    }

    //Money back can't lower a category below nothing spent in that month. What's above it was received, so it's income:
    //otherwise a month would show less than nothing spent, and more saved than earned.
    private static void countTheRestAsIncome(Map<Key, Sum> sums) {
        for (Key back : List.copyOf(sums.keySet())) {
            if (back.kind() != CategoryKind.SPENDING || back.direction() != TransactionDirection.INBOUND) continue;
            Sum received = sums.get(back);
            Sum spent = sums.get(new Key(back.month(), back.categoryId(), CategoryKind.SPENDING, TransactionDirection.OUTBOUND));
            if (received.amount == null || spent != null && spent.amount == null) continue;
            BigDecimal rest = received.amount.add(spent == null ? BigDecimal.ZERO : spent.amount).negate();
            if (rest.signum() <= 0) continue;
            Sum income = new Sum();
            income.amount = rest;
            sums.put(new Key(back.month(), back.categoryId(), CategoryKind.INCOME, TransactionDirection.INBOUND), income);
            if (spent == null) {
                //Nothing was spent there at all, so its transactions are listed with the income
                income.count = received.count;
                sums.remove(back);
            } else {
                received.amount = spent.amount.negate();
            }
        }
    }

    //At the rate of its day, and below zero when it lowers spending
    private static BigDecimal worth(Transaction transaction, boolean moneyBack, Rates rates, String main) {
        return rates.convertOn(transaction.getAmount(), transaction.getCurrency(), main, transaction.getBookingDate())
                .map(amount -> moneyBack ? amount.negate() : amount).orElse(null);
    }

    private static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}

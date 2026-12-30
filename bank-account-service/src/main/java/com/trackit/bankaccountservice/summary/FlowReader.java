package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

//What came in and went out of accounts, each amount in the main currency at the NBP rate of its day. The one place that
//says when a transaction counts and as what, for the summary and for budgets.
@Component
@RequiredArgsConstructor
class FlowReader {

    private final TransactionRepository transactionRepository;
    private final RatesClient ratesClient;

    //amount is below zero when it lowers spending, and null without a rate
    record Flow(LocalDate day, Category category, CategoryKind kind, TransactionDirection direction, BigDecimal amount,
                boolean repayment) {

        UUID categoryId() {
            return category == null ? null : category.getId();
        }
    }

    //By day, and then what others paid back
    record Flows(List<Flow> all, Rates rates) {}

    //withoutPersonal leaves out what the user keeps from their partner
    Flows read(List<BankAccount> accounts, LocalDate from, LocalDate to, String main, boolean withoutPersonal) {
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

        return new Flows(Stream.concat(
                transactions.stream().sorted(Comparator.comparing(Transaction::getBookingDate)).map(transaction -> {
                    CategoryKind kind = kindOf(transaction);
                    boolean moneyBack = kind == CategoryKind.SPENDING && transaction.getDirection() == TransactionDirection.INBOUND;
                    return new Flow(transaction.getBookingDate(), transaction.getCategory(), kind, transaction.getDirection(),
                            worth(transaction, moneyBack, rates, main), false);
                }),
                //On the day and in the category of the expense
                repayments.stream().map(repayment -> new Flow(repayment.getRepays().getBookingDate(),
                        repayment.getRepays().getCategory(), kindOf(repayment.getRepays()), TransactionDirection.INBOUND,
                        worth(repayment, true, rates, main), true))).toList(), rates);
    }

    private static CategoryKind kindOf(Transaction transaction) {
        return CategoryKind.of(transaction.getCategory(), transaction.getDirection() == TransactionDirection.INBOUND);
    }

    private static BigDecimal worth(Transaction transaction, boolean moneyBack, Rates rates, String main) {
        return rates.convertOn(transaction.getAmount(), transaction.getCurrency(), main, transaction.getBookingDate())
                .map(amount -> moneyBack ? amount.negate() : amount).orElse(null);
    }
}

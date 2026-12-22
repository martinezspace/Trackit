package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.Categoriser;
import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.category.DepositWords;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

//Finds the user's fixed-term deposits in their transactions. Banks don't list them as accounts, so without this the
//money would seem spent until it came back. Nothing is stored: a deposit is what its transactions say.
//One the user filed as spending isn't a deposit, which is how they correct a wrong guess.
final class Deposits {

    //Ended early, a deposit can come back with a fee taken off. Paid back in full, it comes with interest.
    private static final BigDecimal LEAST_BACK = new BigDecimal("0.9");
    private static final BigDecimal MOST_BACK = new BigDecimal("1.2");
    private static final int TRANSFER_DAYS = 3;

    //What's on it from each day that changed it
    record Deposit(Transaction opening, String number, SortedMap<LocalDate, BigDecimal> amounts) {

        String currency() {
            return opening.getCurrency();
        }

        BigDecimal amountOn(LocalDate date) {
            SortedMap<LocalDate, BigDecimal> until = amounts.headMap(date.plusDays(1));
            return until.isEmpty() ? BigDecimal.ZERO : until.get(until.lastKey());
        }

        private BigDecimal left() {
            return amounts.get(amounts.lastKey());
        }

        private boolean open() {
            return left().signum() > 0;
        }

        private void paidBack(Transaction back) {
            boolean whole = back.getAmount().compareTo(left().multiply(LEAST_BACK)) >= 0;
            amounts.put(back.getBookingDate(), whole ? BigDecimal.ZERO : left().subtract(back.getAmount()));
        }
    }

    private Deposits() {
    }

    //Takes all of the user's transactions and accounts, because a deposit can be paid back to another account
    static List<Deposit> find(Collection<Transaction> transactions, Collection<BankAccount> accounts) {
        Set<String> ownNumbers = accounts.stream().map(BankAccount::getIban).filter(Objects::nonNull)
                .map(Categoriser::compact).collect(Collectors.toSet());
        Map<LocalDate, List<Transaction>> days = transactions.stream()
                .filter(transaction -> !transaction.isManual() && isInTheBalance(transaction))
                .collect(Collectors.groupingBy(Transaction::getBookingDate, TreeMap::new, Collectors.toList()));

        List<Deposit> found = new ArrayList<>();
        for (List<Transaction> day : days.values()) {
            //Paid back first, because a deposit is often opened again with the same money on the same day
            List<Transaction> unmatched = day.stream()
                    .filter(transaction -> transaction.getDirection() == TransactionDirection.INBOUND)
                    .filter(transaction -> !payBack(transaction, found))
                    .toList();
            day.stream()
                    .filter(transaction -> DepositWords.opens(transaction.getDirection(), text(transaction)))
                    .filter(transaction -> !isSpending(transaction))
                    .filter(transaction -> !staysOnOwnAccount(transaction, ownNumbers, transactions))
                    .forEach(transaction -> open(transaction, found));
            //Opened and cancelled on one day
            unmatched.forEach(transaction -> payBack(transaction, found));
        }
        return found;
    }

    private static void open(Transaction opening, List<Deposit> found) {
        String number = numberOf(opening);
        Deposit same = number == null ? null : openWith(number, opening, found);
        if (same != null) {
            same.amounts().put(opening.getBookingDate(), same.left().add(opening.getAmount()));
            return;
        }
        SortedMap<LocalDate, BigDecimal> amounts = new TreeMap<>();
        amounts.put(opening.getBookingDate(), opening.getAmount());
        found.add(new Deposit(opening, number, amounts));
    }

    //The deposit's own number is certain. Without a match, the bank's words and a fitting amount have to do.
    private static boolean payBack(Transaction back, List<Deposit> found) {
        String text = text(back);
        String number = numberOf(back);
        Deposit deposit = number == null ? null : openWith(number, back, found);
        if (deposit != null) {
            if (!DepositWords.onlyInterest(text)) deposit.paidBack(back);
            return true;
        }
        if (!DepositWords.returns(back.getDirection(), text)) return false;
        deposit = found.stream()
                .filter(each -> each.open() && each.currency().equals(back.getCurrency()))
                .filter(each -> back.getAmount().compareTo(each.left().multiply(LEAST_BACK)) >= 0
                        && back.getAmount().compareTo(each.left().multiply(MOST_BACK)) <= 0)
                .min(Comparator.comparing(each -> each.left().subtract(back.getAmount()).abs()))
                .orElse(null);
        if (deposit == null) return false;
        deposit.paidBack(back);
        return true;
    }

    private static Deposit openWith(String number, Transaction transaction, List<Deposit> found) {
        return found.stream()
                .filter(each -> each.open() && number.equals(each.number())
                        && each.currency().equals(transaction.getCurrency()))
                .findFirst().orElse(null);
    }

    //The account's known balance is from one day, and doesn't have what came after it
    private static boolean isInTheBalance(Transaction transaction) {
        BankAccount account = transaction.getAccount();
        return account.getCurrentBalance() == null || account.getBalanceUpdatedAt() == null
                || !transaction.getBookingDate().isAfter(account.getBalanceUpdatedAt().toLocalDate());
    }

    private static boolean isSpending(Transaction transaction) {
        return transaction.getCategory() != null
                && CategoryKind.of(transaction.getCategory().getCode(), false) == CategoryKind.SPENDING;
    }

    //Titled as a deposit, but sent to an account that's counted already
    private static boolean staysOnOwnAccount(Transaction out, Set<String> ownNumbers, Collection<Transaction> all) {
        String number = numberOf(out);
        if (number != null) return ownNumbers.contains(number);
        return all.stream().anyMatch(in -> in.getDirection() == TransactionDirection.INBOUND
                && !in.getAccount().getId().equals(out.getAccount().getId())
                && in.getCurrency().equals(out.getCurrency())
                && in.getAmount().compareTo(out.getAmount()) == 0
                && Math.abs(ChronoUnit.DAYS.between(out.getBookingDate(), in.getBookingDate())) <= TRANSFER_DAYS);
    }

    private static String numberOf(Transaction transaction) {
        String number = transaction.getCounterpartyAccount();
        return number == null || number.isBlank() ? null : Categoriser.compact(number);
    }

    private static String text(Transaction transaction) {
        return Objects.toString(transaction.getMerchantName(), "") + " "
                + Objects.toString(transaction.getDescription(), "");
    }
}

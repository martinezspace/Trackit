package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.OtherAccount;
import com.trackit.bankaccountservice.model.OtherAccountAnswer;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.model.TransactionRule;
import com.trackit.bankaccountservice.model.RuleMatchField;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.OtherAccountRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.repository.TransactionRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

//Gives every transaction a category, except those the user chose themselves (MANUAL), which are never changed.
//Also writes down who each one is with (Payees), which rules and sorting go by.
//In this order: the user's own rules, money moved between their own accounts, then the starter guesses.
//Runs over all of a user's transactions, so that a new rule or account changes older ones too.
@Service
@RequiredArgsConstructor
public class Categoriser {

    //A transfer can take a few days to arrive, over a weekend for one
    static final int TRANSFER_DAYS = 3;

    private final TransactionRepository transactionRepository;
    private final TransactionRuleRepository ruleRepository;
    private final CategoryRepository categoryRepository;
    private final BankAccountRepository accountRepository;
    private final OtherAccountRepository otherAccountRepository;

    private static final Set<SystemCategory> NAMES_ITS_PURPOSE = Set.of(SystemCategory.INVESTING, SystemCategory.TAXES,
            SystemCategory.FEES, SystemCategory.INTEREST);

    //Returns how many transactions changed category
    @Transactional
    public int categorise(UUID userId) {
        List<TransactionRule> rules = ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId);
        Map<String, Category> system = categoryRepository.findByCodeIsNotNull().stream()
                .collect(Collectors.toMap(Category::getCode, category -> category));
        List<BankAccount> accounts = accountRepository.findByUserId(userId);
        Set<Set<String>> owners = OwnName.of(accounts.stream().map(BankAccount::getOwnerName).toList());
        Set<String> ownNumbers = accounts.stream()
                .map(BankAccount::getIban).filter(Objects::nonNull).map(Categoriser::compact)
                .collect(Collectors.toSet());

        //The user said these are someone else's, even when a name or the bank's words say otherwise
        Set<String> notMine = otherAccountRepository.findByUserId(userId).stream()
                .filter(other -> other.getAnswer() == OtherAccountAnswer.NOT_MINE).map(OtherAccount::getNumber)
                .filter(number -> !ownNumbers.contains(number)).collect(Collectors.toSet());

        List<Transaction> all = transactionRepository.findByUserId(userId);
        //Older transactions get theirs here, and all of them a better one when Payees learns more
        all.forEach(transaction -> transaction.setPayee(Payees.of(transaction.getMerchantName(),
                transaction.getDescription())));
        List<Transaction> open = all.stream()
                .filter(transaction -> transaction.getCategorizationStatus() != CategorizationStatus.MANUAL)
                .toList();

        Map<Transaction, Category> chosen = new HashMap<>();
        List<Transaction> unruled = new ArrayList<>();
        for (Transaction transaction : open) {
            Category byRule = byRule(transaction, rules);
            if (byRule != null) chosen.put(transaction, byRule);
            else unruled.add(transaction);
        }

        Category transfer = system.get(SystemCategory.OWN_TRANSFER.name());
        Set<Transaction> transfers = transfers(unruled, ownNumbers);
        for (Transaction transaction : unruled) {
            if (transfers.contains(transaction)) {
                chosen.put(transaction, transfer);
                continue;
            }
            Optional<SystemCategory> guess = StarterRules.guess(transaction.getDirection(), transaction.getMerchantName(),
                    transaction.getDescription());
            if (transaction.getCounterpartyAccount() != null && notMine.contains(compact(transaction.getCounterpartyAccount()))) {
                guess.filter(category -> category != SystemCategory.OWN_TRANSFER)
                        .ifPresent(category -> chosen.put(transaction, system.get(category.name())));
                continue;
            }
            //Their name is also on what they pay a broker or the tax office, and on what the bank charges them
            if (OwnName.isIn(transaction.getMerchantName(), owners) && guess.filter(NAMES_ITS_PURPOSE::contains).isEmpty()) {
                chosen.put(transaction, transfer);
                continue;
            }
            guess.map(category -> system.get(category.name()))
                    .ifPresent(category -> chosen.put(transaction, category));
        }

        int changed = 0;
        for (Transaction transaction : open) {
            Category category = chosen.get(transaction);
            CategorizationStatus status = category == null ? CategorizationStatus.UNCATEGORIZED : CategorizationStatus.AUTO;
            if (sameCategory(transaction.getCategory(), category) && transaction.getCategorizationStatus() == status) {
                continue;
            }
            transaction.setCategory(category);
            transaction.setCategorizationStatus(status);
            changed++;
        }
        return changed;
    }

    private static Category byRule(Transaction transaction, List<TransactionRule> rules) {
        return rules.stream().filter(rule -> matches(rule, transaction)).map(TransactionRule::getCategory)
                .findFirst().orElse(null);
    }

    static boolean matches(TransactionRule rule, Transaction transaction) {
        if (rule.getAmountMin() != null && transaction.getAmount().compareTo(rule.getAmountMin()) < 0) return false;
        if (rule.getAmountMax() != null && transaction.getAmount().compareTo(rule.getAmountMax()) > 0) return false;
        if (rule.getDirection() != null && rule.getDirection() != transaction.getDirection()) return false;
        if (rule.getMatchField() == RuleMatchField.ACCOUNT) {
            return transaction.getCounterpartyAccount() != null
                    && compact(transaction.getCounterpartyAccount()).equals(compact(rule.getMatchPattern()));
        }
        if (rule.getMatchField() == RuleMatchField.PAYEE) {
            return transaction.getPayee() != null && transaction.getPayee().equalsIgnoreCase(rule.getMatchPattern());
        }
        String pattern = rule.getMatchPattern().toLowerCase(Locale.ROOT);
        boolean inDescription = contains(transaction.getDescription(), pattern);
        boolean inMerchant = contains(transaction.getMerchantName(), pattern);
        return switch (rule.getMatchField()) {
            case DESCRIPTION -> inDescription;
            case MERCHANT -> inMerchant;
            case BOTH -> inDescription || inMerchant;
            case ACCOUNT, PAYEE -> false;
        };
    }

    private static boolean contains(String text, String pattern) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(pattern);
    }

    //Sent to the number of another of the user's accounts, or one out and one in of the same amount and currency
    //on two of their accounts within a few days. A transaction naming someone else's number is never one.
    private static Set<Transaction> transfers(List<Transaction> transactions, Set<String> ownNumbers) {
        Set<Transaction> found = new HashSet<>();
        List<Transaction> rest = new ArrayList<>();
        for (Transaction transaction : transactions) {
            String other = transaction.getCounterpartyAccount() == null ? null : compact(transaction.getCounterpartyAccount());
            String own = transaction.getAccount().getIban() == null ? null : compact(transaction.getAccount().getIban());
            if (other != null && !other.equals(own) && ownNumbers.contains(other)) found.add(transaction);
            else if (other == null) rest.add(transaction);
        }

        //Each out is paired with the nearest in, at most once
        List<Transaction> ins = rest.stream()
                .filter(transaction -> transaction.getDirection() == TransactionDirection.INBOUND).toList();
        Set<Transaction> paired = new HashSet<>();
        rest.stream()
                .filter(transaction -> transaction.getDirection() == TransactionDirection.OUTBOUND)
                .sorted(Comparator.comparing(Transaction::getBookingDate))
                .forEach(out -> ins.stream()
                        .filter(in -> !paired.contains(in)
                                && !in.getAccount().getId().equals(out.getAccount().getId())
                                && in.getCurrency().equals(out.getCurrency())
                                && in.getAmount().compareTo(out.getAmount()) == 0
                                && Math.abs(ChronoUnit.DAYS.between(out.getBookingDate(), in.getBookingDate()))
                                <= TRANSFER_DAYS)
                        .min(Comparator.comparing(in -> Math.abs(ChronoUnit.DAYS.between(out.getBookingDate(),
                                in.getBookingDate()))))
                        .ifPresent(in -> {
                            paired.add(in);
                            found.add(in);
                            found.add(out);
                        }));
        return found;
    }

    private static boolean sameCategory(Category a, Category b) {
        return a == null ? b == null : b != null && a.getId().equals(b.getId());
    }

    //Statements write numbers with spaces, banks with or without the country
    public static String compact(String number) {
        String digits = number.replaceAll("[\\s']", "").toUpperCase(Locale.ROOT);
        return digits.matches("[A-Z]{2}\\d+") ? digits.substring(2) : digits;
    }
}

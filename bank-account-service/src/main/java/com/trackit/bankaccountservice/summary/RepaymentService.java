package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.category.SystemCategory;
import com.trackit.bankaccountservice.dto.RepaymentsResponseDTO;
import com.trackit.bankaccountservice.dto.RepaymentsResponseDTO.RepaymentResponseDTO;
import com.trackit.bankaccountservice.dto.SharedExpenseResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.fx.MainCurrency;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Money others paid back for an expense, such as a holiday house one person paid for. */
@Service
@RequiredArgsConstructor
public class RepaymentService {

    public static final String NOT_AN_EXPENSE = "Only money you spent can be paid back";
    public static final String NOT_RECEIVED = "Only money you received can pay something back";

    //People send their share when it's booked, or once they're back
    static final int DAYS_BEFORE = 60;
    static final int DAYS_AFTER = 90;
    //Never from friends
    private static final Set<String> NEVER = Set.of(SystemCategory.SALARY.name(), SystemCategory.INTEREST.name(),
            SystemCategory.OWN_TRANSFER.name(), SystemCategory.INVESTING.name());

    private final TransactionRepository repository;
    private final RatesClient ratesClient;
    private final SharedExpenses sharedExpenses;

    private record Candidate(Transaction transaction, BigDecimal worth, boolean chosen, boolean suggested) {}

    /** Expenses others seem to have paid a part of, until the user says who did, or that nobody did. */
    @Transactional(readOnly = true)
    public List<SharedExpenseResponseDTO> suggestions(UUID userId, String currency) {
        String main = MainCurrency.of(currency);
        List<SharedExpenses.Shared> found = sharedExpenses.find(userId);
        Rates rates = ratesFor(found.stream().flatMap(each -> each.payments().stream()).toList(), main);
        return found.stream().map(each -> {
            BigDecimal sum = BigDecimal.ZERO;
            for (Transaction payment : each.payments()) {
                BigDecimal worth = worth(payment, rates, main);
                sum = sum == null || worth == null ? null : sum.add(worth);
            }
            Transaction expense = each.expense();
            return new SharedExpenseResponseDTO(expense.getId().toString(), expense.getPayee(),
                    expense.getBookingDate().toString(), each.people(), main, money(sum));
        }).toList();
    }

    @Transactional(readOnly = true)
    public RepaymentsResponseDTO find(UUID userId, UUID expenseId, String currency) {
        String main = MainCurrency.of(currency);
        Transaction expense = expense(userId, expenseId);
        List<Transaction> chosen = repository.findByRepays_Id(expenseId);
        Set<UUID> suggested = expense.isRepaymentsAnswered() ? Set.of() : sharedExpenses.find(userId).stream()
                .filter(each -> each.expense().getId().equals(expenseId)).flatMap(each -> each.payments().stream())
                .map(Transaction::getId).collect(Collectors.toSet());
        LocalDate day = expense.getBookingDate();
        List<Transaction> possible = repository.findByUserIdAndDirectionAndRepaysIsNullAndBookingDateBetween(userId,
                        TransactionDirection.INBOUND, day.minusDays(DAYS_BEFORE), day.plusDays(DAYS_AFTER)).stream()
                .filter(each -> each.getCategory() == null || each.getCategory().getCode() == null
                        || !NEVER.contains(each.getCategory().getCode())).toList();

        List<Transaction> all = Stream.of(List.of(expense), chosen, possible).flatMap(Collection::stream).toList();
        Rates rates = ratesFor(all, main);
        BigDecimal cost = worth(expense, rates, main);
        List<RepaymentResponseDTO> payments = Stream.concat(
                        chosen.stream().map(each -> new Candidate(each, worth(each, rates, main), true, false)),
                        possible.stream().map(each -> new Candidate(each, worth(each, rates, main), false,
                                        suggested.contains(each.getId())))
                                //Nobody pays back more than it cost
                                .filter(each -> cost == null || each.worth() == null || each.worth().compareTo(cost) <= 0))
                .sorted(Comparator.comparing(Candidate::chosen).reversed()
                        .thenComparing(Comparator.comparing(Candidate::suggested).reversed())
                        .thenComparing(Candidate::worth, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(each -> each.transaction().getBookingDate())
                        .thenComparing(each -> each.transaction().getId()))
                .map(RepaymentService::toDTO).toList();
        return new RepaymentsResponseDTO(main, money(cost), payments);
    }

    /** These and no others pay back the expense, or nobody does. Either way it isn't suggested again. One that paid back another expense moves to this one. */
    @Transactional
    public void save(UUID userId, UUID expenseId, Collection<UUID> transactionIds) {
        Transaction expense = expense(userId, expenseId);
        Set<UUID> ids = new HashSet<>(transactionIds);
        List<Transaction> payments = ids.stream().map(id -> owned(userId, id)).toList();
        if (payments.stream().anyMatch(each -> each.getDirection() != TransactionDirection.INBOUND)) {
            throw new IllegalArgumentException(NOT_RECEIVED);
        }
        repository.findByRepays_Id(expenseId).stream().filter(each -> !ids.contains(each.getId()))
                .forEach(each -> each.setRepays(null));
        payments.forEach(each -> each.setRepays(expense));
        expense.setRepaymentsAnswered(true);
    }

    private Transaction expense(UUID userId, UUID id) {
        Transaction expense = owned(userId, id);
        if (expense.getDirection() != TransactionDirection.OUTBOUND
                || CategoryKind.of(expense.getCategory(), false) != CategoryKind.SPENDING) {
            throw new IllegalArgumentException(NOT_AN_EXPENSE);
        }
        return expense;
    }

    private Transaction owned(UUID userId, UUID id) {
        return repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));
    }

    private Rates ratesFor(List<Transaction> transactions, String main) {
        if (transactions.stream().allMatch(each -> each.getCurrency().equals(main))) return Rates.none();
        //A few days earlier, because a weekend's rate is the one before it
        return ratesClient.since(transactions.stream().map(Transaction::getBookingDate)
                .min(Comparator.naturalOrder()).orElseThrow().minusDays(7));
    }

    private static BigDecimal worth(Transaction transaction, Rates rates, String main) {
        return rates.convertOn(transaction.getAmount(), transaction.getCurrency(), main, transaction.getBookingDate())
                .orElse(null);
    }

    private static RepaymentResponseDTO toDTO(Candidate each) {
        Transaction transaction = each.transaction();
        return new RepaymentResponseDTO(transaction.getId().toString(), transaction.getPayee(),
                transaction.getDescription(), transaction.getBookingDate().toString(),
                transaction.getAmount().toPlainString(), transaction.getCurrency(), money(each.worth()), each.chosen(),
                each.suggested());
    }

    private static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}

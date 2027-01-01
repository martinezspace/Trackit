package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO;
import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO.SummaryAccountResponseDTO;
import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO.SummaryFlowResponseDTO;
import com.trackit.bankaccountservice.dto.SpendingDaysResponseDTO;
import com.trackit.bankaccountservice.dto.SpendingDaysResponseDTO.SpendingDayResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.fx.MainCurrency;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.model.BankAccount;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

//Income and spending of the chosen accounts per month and category, in the user's main currency.
//Worked out on request. Each amount is converted at the NBP rate of its day.
@Service
@RequiredArgsConstructor
public class BankSummaryService {

    private static final int MOST_YEARS = 10;

    private final BankAccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final FlowReader flowReader;

    //No accounts means all of them, closed ones too, because their past still counts. withoutPersonal leaves out what
    //the user keeps from their partner.
    @Transactional(readOnly = true)
    public BankSummaryResponseDTO summary(UUID userId, Collection<UUID> accountIds, LocalDate from, LocalDate to,
                                          String currency, boolean withoutPersonal) {
        String main = MainCurrency.of(currency);
        if (from.isAfter(to)) throw new IllegalArgumentException("The period ends before it starts");
        List<BankAccount> accounts = chosen(userId, accountIds);

        FlowReader.Flows flows = flowReader.read(accounts, from, to, main, withoutPersonal);
        Rates rates = flows.rates();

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

        response.setFlows(flows(flows.all()));
        response.setFirstDate(accounts.isEmpty() ? null : transactionRepository
                .findFirstBookingDate(accounts.stream().map(BankAccount::getId).toList())
                .map(LocalDate::toString).orElse(null));
        return response;
    }

    //How spending added up day by day. It ends at what the summary of the same period gives, so money back lowers a
    //category here only to nothing spent in it that month too.
    @Transactional(readOnly = true)
    public SpendingDaysResponseDTO days(UUID userId, Collection<UUID> accountIds, LocalDate from, LocalDate to,
                                        String currency, boolean withoutPersonal) {
        String main = MainCurrency.of(currency);
        if (from.isAfter(to)) throw new IllegalArgumentException("The period ends before it starts");
        if (from.plusYears(MOST_YEARS).isBefore(to)) throw new IllegalArgumentException("The period is too long");

        Map<LocalDate, List<FlowReader.Flow>> byDay = flowReader
                .read(chosen(userId, accountIds), from, to, main, withoutPersonal).all().stream()
                .filter(flow -> flow.kind() == CategoryKind.SPENDING)
                .collect(Collectors.groupingBy(FlowReader.Flow::day));
        Map<UUID, BigDecimal> ofMonth = new HashMap<>();
        BigDecimal earlierMonths = BigDecimal.ZERO;
        BigDecimal spent = BigDecimal.ZERO;
        List<SpendingDayResponseDTO> days = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            if (day.getDayOfMonth() == 1) {
                earlierMonths = spent;
                ofMonth.clear();
            }
            for (FlowReader.Flow flow : byDay.getOrDefault(day, List.of())) {
                //One unknown amount makes everything after it unknown
                if (flow.amount() == null) earlierMonths = null;
                else ofMonth.merge(flow.categoryId(), flow.amount(), BigDecimal::add);
            }
            spent = earlierMonths == null ? null : ofMonth.values().stream().map(BigDecimal.ZERO::max)
                    .reduce(earlierMonths, BigDecimal::add);
            days.add(new SpendingDayResponseDTO(day.toString(), money(spent)));
        }
        return new SpendingDaysResponseDTO(main, days);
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

        static Key of(FlowReader.Flow flow) {
            return new Key(YearMonth.from(flow.day()), flow.categoryId(), flow.kind(), flow.direction());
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

    private static List<SummaryFlowResponseDTO> flows(List<FlowReader.Flow> flows) {
        Map<Key, Sum> sums = new LinkedHashMap<>();
        flows.forEach(flow -> {
            Sum sum = sums.computeIfAbsent(Key.of(flow), ignored -> new Sum());
            sum.add(flow.amount());
            if (!flow.repayment()) sum.count++;
        });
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

    private static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}

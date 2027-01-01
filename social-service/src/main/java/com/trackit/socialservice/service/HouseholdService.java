package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.client.OwnerDataClient.Paid;
import com.trackit.socialservice.dto.HouseholdCostsResponseDTO;
import com.trackit.socialservice.dto.HouseholdCostsResponseDTO.HouseholdCategoryResponseDTO;
import com.trackit.socialservice.dto.HouseholdCostsResponseDTO.HouseholdPayerResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO.HouseholdHoldingResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO.HouseholdAccountResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO.HouseholdDayResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO.HouseholdPartResponseDTO;
import com.trackit.socialservice.dto.HouseholdOwner;
import com.trackit.socialservice.dto.HouseholdPaymentsResponseDTO;
import com.trackit.socialservice.dto.HouseholdPaymentsResponseDTO.HouseholdPaymentResponseDTO;
import com.trackit.socialservice.dto.HouseholdPaymentsResponseDTO.PaidBackResponseDTO;
import com.trackit.socialservice.dto.HouseholdSpendingDaysResponseDTO;
import com.trackit.socialservice.dto.HouseholdSpendingDaysResponseDTO.HouseholdSpendingDayResponseDTO;
import com.trackit.socialservice.dto.ReturnsResponseDTO;
import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.dto.client.BankAccountDTO;
import com.trackit.socialservice.dto.client.BankBalancesDTO;
import com.trackit.socialservice.dto.client.BankSummaryDTO;
import com.trackit.socialservice.dto.client.CategoryDTO;
import com.trackit.socialservice.dto.client.PortfolioDTO;
import com.trackit.socialservice.dto.client.SpendingDaysDTO;
import com.trackit.socialservice.dto.client.TransactionsDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What two partners share with each other, put together. Each person's part is asked for as that person, only for the
 * accounts HouseholdAccounts names, and only what's listed in the answers here leaves this service. Nothing is stored.
 */
@Service
@RequiredArgsConstructor
public class HouseholdService {

    private static final int PAGE = 20;
    //As many as bank-account-service gives at once
    private static final int MOST = 2000;

    private final HouseholdAccounts accounts;
    private final HouseholdCategories categories;
    private final OwnerDataClient owners;
    private final Clock clock;

    public HouseholdMoneyResponseDTO money(UUID viewerId, LocalDate from, LocalDate to, String currency) {
        String main = NumbersService.mainCurrency(currency);
        LocalDate today = LocalDate.now(clock);
        LocalDate last = to == null || to.isAfter(today) ? today : to;
        if (from != null && from.isAfter(last)) throw new IllegalArgumentException("The period ends before it starts");

        List<HouseholdAccounts.Investments> investments = accounts.investments(viewerId);
        List<HouseholdAccounts.Banks> banks = accounts.balances(viewerId);
        if (investments.isEmpty() && banks.isEmpty()) {
            return new HouseholdMoneyResponseDTO(main, null, null, List.of());
        }

        Map<HouseholdOwner, PortfolioDTO> portfolios = new EnumMap<>(HouseholdOwner.class);
        investments.forEach(each -> portfolios.put(each.owner(), HouseholdAccounts.ask("Investments",
                () -> owners.sharedPortfolio(each.userId(), each.ids(), from, last, main))));
        //Since the first investment, as on the Dashboard. Banks alone have no first day to go by, so it's a year.
        LocalDate first = from != null ? from : portfolios.values().stream().flatMap(each -> each.days().stream())
                .map(PortfolioDTO.Day::date).min(Comparator.naturalOrder()).orElse(last.minusYears(1));

        Map<HouseholdOwner, List<HouseholdAccountResponseDTO>> listed = new EnumMap<>(HouseholdOwner.class);
        investments.forEach(each -> each.accounts().forEach(account -> add(listed, each.owner(),
                investmentAccount(account, portfolios.get(each.owner())))));
        Map<HouseholdOwner, Map<LocalDate, BigDecimal>> balances = new EnumMap<>(HouseholdOwner.class);
        for (HouseholdAccounts.Banks each : banks) {
            BankBalancesDTO answer = HouseholdAccounts.ask("Bank balances",
                    () -> owners.sharedBalances(each.userId(), each.ids(), first, last, main));
            Map<LocalDate, BigDecimal> days = balances.computeIfAbsent(each.owner(), owner -> new HashMap<>());
            answer.days().forEach(day -> days.put(day.date(), days.containsKey(day.date())
                    ? plus(days.get(day.date()), day.balance()) : day.balance()));
            each.accounts().forEach(account -> add(listed, each.owner(), bankAccount(account, answer)));
        }

        List<HouseholdPartResponseDTO> parts = listed.entrySet().stream()
                .map(entry -> new HouseholdPartResponseDTO(entry.getKey().name(),
                        days(first, last, portfolios.get(entry.getKey()), balances.get(entry.getKey())),
                        entry.getValue()))
                .toList();
        return new HouseholdMoneyResponseDTO(main, first.toString(), last.toString(), parts);
    }

    public HouseholdCostsResponseDTO costs(UUID viewerId, LocalDate from, LocalDate to, String currency) {
        String main = NumbersService.mainCurrency(currency);
        Map<HouseholdOwner, BigDecimal> spent = new EnumMap<>(HouseholdOwner.class);
        Map<String, Total> totals = new LinkedHashMap<>();
        for (HouseholdAccounts.Banks each : accounts.payments(viewerId)) {
            BankSummaryDTO summary = HouseholdAccounts.ask("Bank summary",
                    () -> owners.sharedSummary(each.userId(), each.ids(), from, to, main));
            Map<UUID, CategoryDTO> own = categories.of(each.userId());
            spent.putIfAbsent(each.owner(), BigDecimal.ZERO);
            for (BankSummaryDTO.Flow flow : summary.flows()) {
                if (!"SPENDING".equals(flow.kind())) continue;
                spent.put(each.owner(), plus(spent.get(each.owner()), flow.amount()));
                CategoryDTO category = flow.categoryId() == null ? null : own.get(flow.categoryId());
                totals.computeIfAbsent(HouseholdCategories.keyOf(category), key -> new Total(category)).add(flow);
            }
        }
        List<HouseholdPayerResponseDTO> payers = Stream.of(HouseholdOwner.values())
                .filter(owner -> owner != HouseholdOwner.JOINT || spent.containsKey(owner))
                .map(owner -> new HouseholdPayerResponseDTO(owner.name(), spent.containsKey(owner),
                        spent.containsKey(owner) ? money(spent.get(owner)) : money(BigDecimal.ZERO)))
                .toList();
        return new HouseholdCostsResponseDTO(main, payers, totals.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.comparing((Total total) -> total.amount,
                        Comparator.nullsLast(Comparator.reverseOrder()))))
                .map(entry -> entry.getValue().toDTO(entry.getKey())).toList());
    }

    //Both people's spending added up day by day. Without any account shared with its payments there are no days.
    public HouseholdSpendingDaysResponseDTO costsByDay(UUID viewerId, LocalDate from, LocalDate to, String currency) {
        String main = NumbersService.mainCurrency(currency);
        Map<LocalDate, BigDecimal> spent = new TreeMap<>();
        for (HouseholdAccounts.Banks each : accounts.payments(viewerId)) {
            SpendingDaysDTO answer = HouseholdAccounts.ask("Bank summary",
                    () -> owners.sharedDays(each.userId(), each.ids(), from, to, main));
            answer.days().forEach(day -> spent.put(day.date(), spent.containsKey(day.date())
                    ? plus(spent.get(day.date()), day.spent()) : day.spent()));
        }
        return new HouseholdSpendingDaysResponseDTO(main, spent.entrySet().stream()
                .map(day -> new HouseholdSpendingDayResponseDTO(day.getKey().toString(), money(day.getValue()))).toList());
    }

    //Without a category, all of them. Page is counted from 0.
    public HouseholdPaymentsResponseDTO payments(UUID viewerId, LocalDate from, LocalDate to, String category,
                                                 int page) {
        int start = Math.max(page, 0) * PAGE;
        //Each person's newest are enough to know which come next in both together
        int needed = Math.min(start + PAGE, MOST);
        List<HouseholdPaymentResponseDTO> found = new ArrayList<>();
        long total = 0;
        for (HouseholdAccounts.Banks each : accounts.payments(viewerId)) {
            for (Paid paid : asked(each.userId(), category)) {
                TransactionsDTO answer = HouseholdAccounts.ask("Bank payments",
                        () -> owners.sharedPayments(each.userId(), each.ids(), from, to, paid, needed));
                total += answer.totalElements();
                answer.content().forEach(payment -> found.add(payment(payment, each, viewerId)));
            }
        }
        return new HouseholdPaymentsResponseDTO(found.stream()
                .sorted(Comparator.comparing(HouseholdPaymentResponseDTO::date)
                        .thenComparing(HouseholdPaymentResponseDTO::id).reversed())
                .skip(start).limit(PAGE).toList(), total);
    }

    //What a category is for one person. Nothing when they don't have it.
    private List<Paid> asked(UUID ownerId, String category) {
        if (category == null || category.isBlank()) return List.of(Paid.ALL);
        if (category.equals(HouseholdCategories.NONE)) return List.of(new Paid(null, true));
        return categories.of(ownerId).values().stream().filter(each -> HouseholdCategories.keyOf(each).equals(category))
                .map(each -> new Paid(each.id(), false)).toList();
    }

    private static final class Total {
        private final CategoryDTO category;
        private BigDecimal amount = BigDecimal.ZERO;
        private int count;

        private Total(CategoryDTO category) {
            this.category = category;
        }

        private void add(BankSummaryDTO.Flow flow) {
            amount = plus(amount, flow.amount());
            count += flow.count();
        }

        private HouseholdCategoryResponseDTO toDTO(String key) {
            boolean own = category != null && category.code() == null;
            return new HouseholdCategoryResponseDTO(key, category == null ? null : category.code(),
                    own ? category.name() : null, money(amount), count);
        }
    }

    //Never the bank's own description, which can have card and account numbers in it
    private static HouseholdPaymentResponseDTO payment(TransactionsDTO.Transaction payment,
                                                                HouseholdAccounts.Banks from, UUID viewerId) {
        return new HouseholdPaymentResponseDTO(payment.id().toString(), from.owner().name(),
                from.userId().equals(viewerId), payment.payee() != null ? payment.payee() : payment.merchantName(),
                payment.bookingDate().toString(),
                money("INBOUND".equals(payment.direction()) ? payment.amount().negate() : payment.amount()), payment.currency(),
                payment.categoryCode(), payment.categoryCode() == null ? payment.categoryName() : null,
                //Missing from an older bank-account-service
                payment.paidBack() == null ? List.of() : payment.paidBack().stream()
                        .map(each -> new PaidBackResponseDTO(each.currency(), money(each.amount()))).toList());
    }

    private static List<HouseholdDayResponseDTO> days(LocalDate first, LocalDate last, PortfolioDTO portfolio,
                                                            Map<LocalDate, BigDecimal> balances) {
        Map<LocalDate, PortfolioDTO.Day> invested = portfolio == null ? Map.of() : portfolio.days().stream()
                .collect(Collectors.toMap(PortfolioDTO.Day::date, Function.identity(), (one, same) -> one));
        return first.datesUntil(last.plusDays(1)).map(date -> {
            PortfolioDTO.Day day = invested.get(date);
            return new HouseholdDayResponseDTO(date.toString(),
                    money(day == null ? BigDecimal.ZERO : day.value()),
                    money(day == null ? BigDecimal.ZERO : day.withoutEarnings()),
                    money(balances == null || !balances.containsKey(date) ? BigDecimal.ZERO : balances.get(date)));
        }).toList();
    }

    //One without anything in the period isn't in the portfolio, so its amounts are unknown
    private static HouseholdAccountResponseDTO investmentAccount(AccountDTO account, PortfolioDTO portfolio) {
        PortfolioDTO.Account numbers = portfolio.accounts().stream()
                .filter(each -> account.id().equals(each.accountId())).findFirst().orElse(null);
        return new HouseholdAccountResponseDTO(account.id().toString(), false, account.displayName(),
                account.brokerName(), account.accountType(),
                numbers == null ? null : money(numbers.performance().value()),
                numbers == null ? null : money(numbers.performance().earned()),
                numbers == null ? ReturnsResponseDTO.NONE : NumbersService.returnsOf(numbers.performance()),
                numbers == null ? null : money(numbers.cash()),
                numbers == null ? List.of() : numbers.holdings().stream().map(HouseholdService::holding).toList());
    }

    private static HouseholdHoldingResponseDTO holding(PortfolioDTO.Holding holding) {
        return new HouseholdHoldingResponseDTO(holding.instrumentId(), holding.name(), holding.ticker(),
                money(holding.performance().value()), money(holding.performance().earned()),
                NumbersService.returnsOf(holding.performance()));
    }

    private static HouseholdAccountResponseDTO bankAccount(BankAccountDTO account, BankBalancesDTO balances) {
        BigDecimal balance = balances.accounts().stream()
                .filter(each -> account.id().equals(each.accountId()) && each.counted())
                .map(BankBalancesDTO.Account::balance).filter(Objects::nonNull).findFirst().orElse(null);
        return new HouseholdAccountResponseDTO(account.id().toString(), true,
                account.displayName() == null || account.displayName().isBlank()
                        ? account.name() : account.displayName(),
                null, account.accountType(), money(balance), null, ReturnsResponseDTO.NONE, null, List.of());
    }

    private static <T> void add(Map<HouseholdOwner, List<T>> lists, HouseholdOwner owner, T item) {
        lists.computeIfAbsent(owner, key -> new ArrayList<>()).add(item);
    }

    //One unknown amount makes the sum unknown
    private static BigDecimal plus(BigDecimal sum, BigDecimal amount) {
        return sum == null || amount == null ? null : sum.add(amount);
    }

    private static String money(BigDecimal amount) {
        return ProfileNumbers.rounded(amount, 2);
    }
}

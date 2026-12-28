package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.dto.RecurringPaymentsResponseDTO;
import com.trackit.bankaccountservice.dto.RecurringPaymentsResponseDTO.NotRecurringResponseDTO;
import com.trackit.bankaccountservice.dto.RecurringPaymentsResponseDTO.RecurringPaymentResponseDTO;
import com.trackit.bankaccountservice.fx.MainCurrency;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.NotRecurring;
import com.trackit.bankaccountservice.repository.NotRecurringRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** The user's subscriptions and bills, what they cost a year, and which ones the user said aren't any. */
@Service
@RequiredArgsConstructor
public class RecurringService {

    //Enough to see a yearly payment twice, and three of them after one was missed
    private static final int YEARS = 3;

    private final TransactionRepository transactionRepository;
    private final NotRecurringRepository notRecurringRepository;
    private final RatesClient ratesClient;
    private final Clock clock;

    @Transactional(readOnly = true)
    public RecurringPaymentsResponseDTO find(UUID userId, String currency) {
        String main = MainCurrency.of(currency);
        LocalDate today = LocalDate.now(clock);
        List<NotRecurring> hidden = notRecurringRepository.findByUserId(userId);
        List<Recurring.Found> found = Recurring.find(transactionRepository.findSince(userId, today.minusYears(YEARS)), today)
                .stream().filter(each -> hidden.stream().noneMatch(answer -> isAbout(answer, each))).toList();
        Rates rates = found.stream().allMatch(each -> each.currency().equals(main)) ? Rates.none()
                //Over a long weekend the newest rate is a few days old
                : ratesClient.since(today.minusDays(14));

        BigDecimal total = BigDecimal.ZERO;
        for (Recurring.Found each : found) {
            if (!each.active()) continue;
            BigDecimal perYear = perYear(each, rates, main);
            total = total == null || perYear == null ? null : total.add(perYear);
        }
        return new RecurringPaymentsResponseDTO(main, money(total), found.stream()
                .sorted(Comparator.comparing(Recurring.Found::active).reversed()
                        .thenComparing(each -> perYear(each, rates, main), Comparator.nullsLast(Comparator.reverseOrder())))
                .map(each -> toDTO(each, perYear(each, rates, main))).toList(),
                hidden.stream().sorted(Comparator.comparing(NotRecurring::getPayee))
                        .map(each -> new NotRecurringResponseDTO(each.getPayee(), each.getCurrency())).toList());
    }

    /** Hides a payee's payments from the list, or shows them again. */
    @Transactional
    public void answer(UUID userId, String payee, String currency, boolean recurring) {
        String name = Recurring.nameOf(payee.strip());
        NotRecurring saved = notRecurringRepository.findByUserIdAndPayeeAndCurrency(userId, name, currency).orElse(null);
        if (recurring) {
            if (saved != null) notRecurringRepository.delete(saved);
        } else if (saved == null) {
            NotRecurring answer = new NotRecurring();
            answer.setUserId(userId);
            answer.setPayee(name);
            answer.setCurrency(currency);
            answer.setAnsweredAt(clock.instant());
            notRecurringRepository.save(answer);
        }
    }

    private static boolean isAbout(NotRecurring answer, Recurring.Found found) {
        return answer.getPayee().equals(Recurring.nameOf(found.payee())) && answer.getCurrency().equals(found.currency());
    }

    private static BigDecimal perYear(Recurring.Found found, Rates rates, String main) {
        return rates.convertNow(found.amount().multiply(BigDecimal.valueOf(found.period().perYear)), found.currency(), main)
                .orElse(null);
    }

    private static RecurringPaymentResponseDTO toDTO(Recurring.Found found, BigDecimal perYear) {
        Category category = found.payments().getLast().getCategory();
        return new RecurringPaymentResponseDTO(found.payments().getLast().getId().toString(), found.payee(),
                category == null ? null : category.getId().toString(), category == null ? null : category.getCode(),
                found.period().name(), money(found.amount()), found.currency(), Recurring.varies(found), money(perYear),
                money(found.before()), found.changedOn() == null ? null : found.changedOn().toString(),
                found.payments().getFirst().getBookingDate().toString(), found.last().toString(), found.next().toString(),
                found.active());
    }

    private static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}

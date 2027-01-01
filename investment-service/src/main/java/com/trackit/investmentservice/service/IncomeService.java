package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.IncomeResponseDTO;
import com.trackit.investmentservice.dto.IncomeResponseDTO.MonthResponseDTO;
import com.trackit.investmentservice.dto.IncomeResponseDTO.PayerResponseDTO;
import com.trackit.investmentservice.dto.IncomeResponseDTO.TaxResponseDTO;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.service.AccountHistoryService.Position;
import com.trackit.investmentservice.service.Performance.Flow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;

import static com.trackit.investmentservice.service.Amounts.money;
import static com.trackit.investmentservice.service.Amounts.percent;
import static com.trackit.investmentservice.service.Amounts.plain;
import static com.trackit.investmentservice.service.Amounts.sum;

//Dividends, profit from sales, costs and tax of one calendar year, for the page "Income and tax".
//The tax is the one the portfolio shows too (YearlyTax).
@Service
@RequiredArgsConstructor
public class IncomeService {

    private final AccountHistoryLoader accountHistoryLoader;
    private final Clock clock;

    //No accounts means all of them, closed ones too. No year means this one.
    @Transactional(readOnly = true)
    public IncomeResponseDTO getIncome(UUID userId, Collection<UUID> accountIds, Integer chosenYear, String currency) {
        LocalDate today = LocalDate.now(clock);
        int year = chosenYear == null ? today.getYear() : chosenYear;
        if (year > today.getYear()) throw new IllegalArgumentException("This year hasn't begun yet");

        List<AccountHistory> accounts = accountHistoryLoader.load(userId, accountIds, currency);
        LocalDate lastDay = LocalDate.of(year, 12, 31);
        Period period = new Period(LocalDate.of(year - 1, 12, 31), lastDay.isAfter(today) ? today : lastDay);
        List<Flow> income = InstrumentPerformance.income(accounts, null, period);

        IncomeResponseDTO response = new IncomeResponseDTO();
        response.setCurrency(currency);
        response.setYear(year);
        response.setFirstYear(accounts.stream().map(account -> account.history().days()).filter(days -> !days.isEmpty())
                .mapToInt(days -> days.getFirst().date().getYear()).min().orElse(today.getYear()));
        response.setDividends(money(sum(income, Flow::amount)));
        response.setInterest(money(sum(accounts, account -> account.interestOnCash(period::covers))));
        response.setSaleProfit(money(sum(accounts, account -> saleProfit(account, period))));
        response.setCosts(money(sum(accounts, account -> account.fees(period::covers))));
        response.setMonths(months(year, income));
        response.setPayers(payers(accounts, period));
        response.setTax(accounts.stream().anyMatch(YearlyTax::isOwedOn) ? tax(accounts, year) : null);
        return response;
    }

    //Shares moved to another broker weren't sold
    private static BigDecimal saleProfit(AccountHistory account, Period period) {
        if (account.importing()) return null;
        return sum(account.sales().stream().filter(sale -> !sale.isMovedOut() && period.covers(sale.getSoldOn())).toList(),
                account::profit);
    }

    private static List<MonthResponseDTO> months(int year, List<Flow> income) {
        return IntStream.rangeClosed(1, 12).mapToObj(number -> {
            YearMonth month = YearMonth.of(year, number);
            MonthResponseDTO response = new MonthResponseDTO();
            response.setMonth(month.toString());
            response.setDividends(money(sum(
                    income.stream().filter(flow -> YearMonth.from(flow.date()).equals(month)).toList(), Flow::amount)));
            return response;
        }).toList();
    }

    private static List<PayerResponseDTO> payers(List<AccountHistory> accounts, Period period) {
        Map<UUID, Instrument> paying = new LinkedHashMap<>();
        accounts.stream().flatMap(account -> account.transactions(null, period::covers))
                .filter(IncomeService::isPayout).map(InvestmentTransaction::getInstrument)
                .forEach(instrument -> paying.putIfAbsent(instrument.getId(), instrument));

        record Payer(Instrument instrument, BigDecimal amount) {}
        return paying.values().stream()
                .map(instrument -> new Payer(instrument, sum(
                        InstrumentPerformance.income(accounts, instrument.getId(), period), Flow::amount)))
                .sorted(Comparator.comparing(Payer::amount, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(payer -> toPayerDTO(payer.instrument(), payer.amount(), accounts, period))
                .toList();
    }

    //A tax row of its own belongs to a payout, but isn't one
    private static boolean isPayout(InvestmentTransaction transaction) {
        return transaction.getInstrument() != null && (transaction.getTransactionType() == TransactionType.DIVIDEND
                || transaction.getTransactionType() == TransactionType.INTEREST);
    }

    private static PayerResponseDTO toPayerDTO(Instrument instrument, BigDecimal amount, List<AccountHistory> accounts,
                                               Period period) {
        UUID id = instrument.getId();
        BigDecimal quantity = accounts.stream().map(account -> account.position(id, period.to())).filter(Objects::nonNull)
                .map(Position::quantity).reduce(BigDecimal.ZERO, BigDecimal::add);

        PayerResponseDTO response = new PayerResponseDTO();
        response.setInstrumentId(id.toString());
        response.setName(instrument.getName());
        response.setTicker(instrument.getTicker());
        response.setAmount(money(amount));
        response.setTimes((int) accounts.stream().flatMap(account -> account.transactions(id, period::covers))
                .filter(IncomeService::isPayout).map(InvestmentTransaction::getTransactionDate).distinct().count());
        response.setQuantity(plain(quantity));
        response.setValuePct(Objects.toString(
                percent(amount, InstrumentPerformance.valueOf(accounts, List.of(id), period.to())), null));
        return response;
    }

    private static TaxResponseDTO tax(List<AccountHistory> accounts, int year) {
        YearlyTax tax = YearlyTax.of(accounts, year);
        AccountHistory any = accounts.getFirst();
        TaxResponseDTO response = new TaxResponseDTO();
        response.setSaleGains(money(any.fromPln(tax.gains())));
        response.setSaleLosses(money(any.fromPln(tax.losses())));
        response.setDividends(money(any.fromPln(tax.dividends())));
        response.setTaken(money(any.fromPln(tax.taken())));
        response.setToPay(money(any.fromPln(tax.toPay())));
        return response;
    }
}

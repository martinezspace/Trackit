package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.OkiTaxResponseDTO;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentDetails;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.UserInstrument;
import com.trackit.investmentservice.repository.UserInstrumentRepository;
import com.trackit.investmentservice.service.OkiTax.Average;
import com.trackit.investmentservice.service.OkiTax.Part;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.trackit.investmentservice.service.Amounts.money;
import static com.trackit.investmentservice.service.Amounts.plain;

//The tax on all of a user's OKIs together, because they share one tax-free amount. See OkiTax.
@Component
@RequiredArgsConstructor
class OkiTaxService {

    private final AccountHistoryLoader accountHistoryLoader;
    private final UserInstrumentRepository userInstrumentRepository;

    //Null when none of the accounts on the page is an OKI, or there were none yet that year.
    //Part of the caller's database transaction.
    OkiTaxResponseDTO estimate(UUID userId, List<AccountHistory> shown, int year) {
        AccountHistory any = shown.stream()
                .filter(account -> account.account().getAccountType() == AccountType.OKI).findFirst().orElse(null);
        if (any == null || year < OkiTax.FIRST_YEAR) return null;

        List<AccountHistory> accounts = accountHistoryLoader.loadOfType(userId, AccountType.OKI, FxRates.PLN);
        Map<UUID, UserInstrument> choices = userInstrumentRepository.findByUserId(userId).stream()
                .collect(Collectors.toMap(choice -> choice.getInstrument().getId(), Function.identity()));
        Map<UUID, Instrument> held = heldIn(year, accounts);
        Map<UUID, Part> parts = new HashMap<>();
        //Until the user says, these count as taxed, so the estimate is rather too high than too low
        List<Instrument> undecided = held.values().stream().filter(instrument -> {
            Boolean answer = InstrumentDetails.of(instrument, choices.get(instrument.getId())).okiTaxFree();
            parts.put(instrument.getId(), instrument.getInstrumentType() == InstrumentType.TREASURY_BOND ? Part.SAVINGS
                    : Boolean.TRUE.equals(answer) ? Part.TAX_FREE : Part.TAXED);
            return answer == null;
        }).sorted(Comparator.comparing(Instrument::getName)).toList();

        Average average = accounts.stream().map(account -> OkiTax.average(account, year, parts::get))
                .reduce(Average.NOTHING, Average::plus);
        BigDecimal rate = OkiTax.rate(year);

        OkiTaxResponseDTO response = new OkiTaxResponseDTO();
        response.setTax(money(any.fromPln(OkiTax.of(average, rate))));
        response.setRatePct(rate == null ? null : plain(rate.movePointRight(2)));
        response.setAverageValue(money(average.total()));
        response.setTaxFreeValue(money(average.canBeTaxFree()));
        response.setTaxFreeLimit(plain(OkiTax.TAX_FREE));
        response.setSavingsValue(money(average.savings()));
        response.setSavingsLimit(plain(OkiTax.TAX_FREE_SAVINGS));
        response.setUndecided(undecided.stream().map(OkiTaxService::toUndecidedDTO).toList());
        return response;
    }

    private static Map<UUID, Instrument> heldIn(int year, List<AccountHistory> accounts) {
        Set<UUID> ids = accounts.stream().flatMap(account -> account.history().days().stream())
                .filter(day -> day.date().getYear() == year)
                .flatMap(day -> day.positions().keySet().stream()).collect(Collectors.toSet());
        return accounts.stream().flatMap(account -> account.history().transactions().stream())
                .map(InvestmentTransaction::getInstrument).filter(Objects::nonNull)
                .filter(instrument -> ids.contains(instrument.getId()))
                .collect(Collectors.toMap(Instrument::getId, Function.identity(), (first, second) -> first));
    }

    private static OkiTaxResponseDTO.UndecidedResponseDTO toUndecidedDTO(Instrument instrument) {
        OkiTaxResponseDTO.UndecidedResponseDTO response = new OkiTaxResponseDTO.UndecidedResponseDTO();
        response.setInstrumentId(instrument.getId().toString());
        response.setName(instrument.getName());
        return response;
    }
}

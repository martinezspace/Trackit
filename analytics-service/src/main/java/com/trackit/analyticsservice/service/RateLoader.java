package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.model.FxRates;
import com.trackit.analyticsservice.repository.FxRateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Currency;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class RateLoader {

    private final FxRateRepository fxRateRepository;

    // The rates needed to show amounts in these currencies in the display currency
    public FxRates load(String displayCurrency, Stream<String> currencies) {
        try {
            Currency.getInstance(displayCurrency);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown currency, use a code such as PLN");
        }
        Set<String> needed = currencies.filter(currency -> currency != null).collect(Collectors.toSet());
        needed.add(displayCurrency);
        return fxRateRepository.load(needed);
    }
}

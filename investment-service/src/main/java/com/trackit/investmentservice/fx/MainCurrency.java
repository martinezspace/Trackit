package com.trackit.investmentservice.fx;

import java.util.Set;

//The currency the user chose in Settings for every amount on their pages
public final class MainCurrency {

    private static final Set<String> CHOICES = Set.of("PLN", "EUR", "USD");

    private MainCurrency() {
    }

    //PLN when none is asked for
    public static String of(String requested) {
        if (requested == null || requested.isBlank()) return FxRates.PLN;
        if (!CHOICES.contains(requested)) throw new IllegalArgumentException("Amounts can be shown in PLN, EUR or USD");
        return requested;
    }
}

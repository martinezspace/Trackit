package com.trackit.bankaccountservice.fx;

import java.util.Set;

//The currency the user chose in Settings for every amount, PLN when none was sent
public final class MainCurrency {

    private static final Set<String> CHOICES = Set.of("PLN", "EUR", "USD");

    private MainCurrency() {
    }

    public static String of(String currency) {
        if (currency == null || currency.isBlank()) return Rates.PLN;
        if (!CHOICES.contains(currency)) throw new IllegalArgumentException("Amounts can be shown in PLN, EUR or USD");
        return currency;
    }
}

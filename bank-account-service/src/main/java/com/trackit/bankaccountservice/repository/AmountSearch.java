package com.trackit.bankaccountservice.repository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Pattern;

//An amount typed where a shop or a person is searched for, such as "114,80", "-1 400" or "250". Whole ones match with
//any grosze, because that's how people remember them.
record AmountSearch(BigDecimal from, BigDecimal to) {

    private static final Pattern AMOUNT = Pattern.compile("[-+\u2212]?(\\d{1,9})(?:[.,](\\d{1,2}))?");

    static Optional<AmountSearch> of(String search) {
        //Spaces between thousands, also the ones that don't break
        var amount = AMOUNT.matcher(search.replaceAll("[\\s\u00a0\u202f]", ""));
        if (!amount.matches()) return Optional.empty();
        String grosze = amount.group(2);
        BigDecimal from = new BigDecimal(amount.group(1) + "." + (grosze == null ? "0" : grosze));
        return Optional.of(new AmountSearch(from, grosze == null ? from.add(new BigDecimal("0.99"))
                : grosze.length() == 1 ? from.add(new BigDecimal("0.09")) : from));
    }
}

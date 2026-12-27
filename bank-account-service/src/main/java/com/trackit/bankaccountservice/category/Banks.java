package com.trackit.bankaccountservice.category;

import java.util.Map;

//Which bank an account number belongs to. Only well-known ones, because a wrong name is worse than none.
public final class Banks {

    //Digits 3 to 6 of a Polish number
    private static final Map<String, String> POLISH = Map.ofEntries(
            Map.entry("1020", "PKO BP"), Map.entry("1030", "Citi Handlowy"), Map.entry("1050", "ING"),
            Map.entry("1090", "Erste"), Map.entry("1140", "mBank"), Map.entry("1160", "Bank Millennium"),
            Map.entry("1240", "Bank Pekao"), Map.entry("1320", "Bank Pocztowy"), Map.entry("1540", "BOŚ Bank"),
            Map.entry("1870", "Nest Bank"), Map.entry("1940", "Credit Agricole"), Map.entry("2030", "BNP Paribas"),
            Map.entry("2490", "Alior Bank"));

    private Banks() {
    }

    /** @param number as Categoriser.compact writes it, or null when it isn't known */
    public static String of(String number) {
        if (number == null) return null;
        if (number.matches("\\d{26}")) return POLISH.get(number.substring(2, 6));
        //Lithuanian ones lose their country, British and Irish ones keep it
        if (number.matches("\\d{2}32500\\d{11}") || number.matches("[A-Z]{2}\\d{2}REVO\\d+")) return "Revolut";
        return null;
    }
}

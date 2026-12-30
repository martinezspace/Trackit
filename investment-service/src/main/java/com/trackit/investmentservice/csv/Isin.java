package com.trackit.investmentservice.csv;

/** The number a share has everywhere: a country, nine letters or digits, and a digit that proves the others. */
final class Isin {

    private Isin() {
    }

    static boolean isValid(String text) {
        if (!text.matches("[A-Z]{2}[A-Z0-9]{9}\\d")) return false;
        StringBuilder digits = new StringBuilder();
        for (char each : text.toCharArray()) digits.append(Character.digit(each, 36));
        int sum = 0;
        for (int i = 0; i < digits.length(); i++) {
            int digit = digits.charAt(digits.length() - 1 - i) - '0';
            if (i % 2 == 1) digit = digit * 2 > 9 ? digit * 2 - 9 : digit * 2;
            sum += digit;
        }
        return sum % 10 == 0;
    }
}

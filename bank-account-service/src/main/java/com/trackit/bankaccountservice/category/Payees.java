package com.trackit.bankaccountservice.category;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//Who a transaction is with, written the same way every time, so that a shop's payments can be told apart from others
//and sorted together. Banks add what changes from one payment to the next: card numbers, amounts, a shop's number,
//its town, a street address or a reference. Those are left out.
//Erste writes card payments as "DOP. VISA 4111******1111 PŁATNOŚĆ KARTĄ 12.34 PLN ZABKA Z1234 K.1 GDANSK", and its
//credit card files as "ZABKA Z1234 K.1 GDANSK PL", both without the other party, so the shop is read from the text.
public final class Payees {

    //After the card's masked number: what was done, its amount and currency, the rate when it was another currency
    //("12.00 USD 1 USD=3.9876 PLN"), then the shop and its town
    private static final Pattern CARD = Pattern.compile(
            "\\d+\\*+\\d+ (.+?) KART[ĄA] [\\d.,]+ [A-Z]{3}(?: \\d+ [A-Z]{3}=[\\d.,]+ [A-Z]{3})? (.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    //The machine's address follows, which says nothing about whom the money went to
    private static final Pattern CASH_MACHINE = Pattern.compile("bankomat|wp[łl]atoma",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    //A card's line in a credit card file: the shop, its town and its country
    private static final Pattern CARD_LINE = Pattern.compile("^(\\S.*) \\S+ [A-Z]{2}$");
    //Where a street address starts in a name, also when the street follows without a space ("UL.DŁUGA")
    private static final Pattern STREET = Pattern.compile("(ul|al|os|pl)\\..*|ul", Pattern.CASE_INSENSITIVE);
    //Left of a word with digits, these are the name (Revolut**1234*, BOLT.EU/O/123). Fewer are a shop's number.
    private static final int NAME_LETTERS = 4;
    //Erste writes an empty part of a name as "None", glued to the word before it ("PayU S.A.None Grunwaldzka")
    private static final Pattern EMPTY_PART = Pattern.compile("(?<=\\S)None\\b");
    private static final int LONGEST = 255;

    private Payees() {
    }

    //Null when there is nothing to go by
    public static String of(String merchant, String description) {
        if (merchant != null && !merchant.isBlank()) return clean(merchant.split(", ")[0]);
        if (description == null || description.isBlank()) return null;
        String text = description.strip().replaceAll("\\s+", " ");

        Matcher card = CARD.matcher(text);
        if (card.find()) {
            if (CASH_MACHINE.matcher(card.group(1)).find()) return card.group(1);
            return clean(withoutLastWord(card.group(2)));
        }
        Matcher line = CARD_LINE.matcher(text);
        if (line.matches()) return clean(line.group(1));
        return clean(text);
    }

    //The town is the last word of a card's line
    private static String withoutLastWord(String text) {
        int space = text.lastIndexOf(' ');
        return space > 0 ? text.substring(0, space) : text;
    }

    //Words with digits are dropped, unless what's left of them is a name. Once there are two words of a name,
    //the first word of numbers or of an address ends it: "Paymentwall Inc 9th St 100" is "Paymentwall Inc", but
    //"Trading 212 Markets Limited" keeps its words after the number.
    private static String clean(String text) {
        List<String> kept = new ArrayList<>();
        for (String word : EMPTY_PART.matcher(text).replaceAll("").strip().split("\\s+")) {
            if (!kept.isEmpty() && STREET.matcher(word).matches()) break;
            if (!word.matches(".*\\d.*")) {
                if (word.matches(".*[\\p{L}\\d].*")) kept.add(word);
                continue;
            }
            String letters = trimmed(word.replaceAll("\\d", ""));
            if (letters.codePoints().filter(Character::isLetter).count() >= NAME_LETTERS) kept.add(letters);
            else if (kept.size() >= 2) break;
        }
        String payee = kept.isEmpty() ? text.strip() : String.join(" ", kept);
        payee = trimmed(payee);
        return payee.length() > LONGEST ? payee.substring(0, LONGEST) : payee;
    }

    //Without marks at either end, such as "*" in "UBR*" or "/" in "BOLT.EU/O/"
    private static String trimmed(String word) {
        return word.replaceAll("^[^\\p{L}\\d]+|[^\\p{L}\\d]+$", "");
    }

    //The same payee whatever the letter case, as banks change it between files
    public static String key(String payee) {
        return payee == null ? null : payee.toLowerCase(Locale.ROOT);
    }
}

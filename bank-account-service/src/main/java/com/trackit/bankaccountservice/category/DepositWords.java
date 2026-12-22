package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.TransactionDirection;

import java.util.Locale;
import java.util.regex.Pattern;

//How banks describe a fixed-term deposit (lokata) being opened and paid back. The only place that knows these words,
//so a bank that uses others is added here. A plain "deposit" isn't one of them: it can be for a flat.
public final class DepositWords {

    private static final Pattern DEPOSIT = whole("lokat(?:a|y|ę|e|ą|o|om|ach|ami)?|lokacie"
            + "|(?:fixed|term|time)[- ](?:term )?deposits?");
    private static final Pattern COST = whole("op[łl]at\\w*|prowizj\\w*|podat\\w*|odset\\w*|fee|tax|interest");
    private static final Pattern INTEREST = whole("odset\\w*|interest");
    private static final Pattern CAPITAL = whole("kapita[łl](?:u|em)?|zamkni[ęe]ci\\w*|zwrot\\w*|zerwani\\w*"
            + "|likwidacj\\w*|rozliczeni\\w*|principal");

    private DepositWords() {
    }

    public static boolean opens(TransactionDirection direction, String text) {
        return direction == TransactionDirection.OUTBOUND && fits(DEPOSIT, text) && !fits(COST, text);
    }

    public static boolean returns(TransactionDirection direction, String text) {
        return direction == TransactionDirection.INBOUND && fits(DEPOSIT, text) && !onlyInterest(text);
    }

    //Interest paid while the deposit stays open
    public static boolean onlyInterest(String text) {
        return fits(INTEREST, text) && !fits(CAPITAL, text);
    }

    private static boolean fits(Pattern words, String text) {
        return text != null && words.matcher(text.toLowerCase(Locale.ROOT)).find();
    }

    private static Pattern whole(String words) {
        return Pattern.compile("(?<![\\p{L}\\d])(?:" + words + ")(?![\\p{L}\\d])", Pattern.UNICODE_CHARACTER_CLASS);
    }
}

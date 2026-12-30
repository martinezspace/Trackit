package com.trackit.bankaccountservice.statement;

import com.trackit.tables.MatchRules;
import com.trackit.tables.MatchRules.Field;
import com.trackit.tables.MatchRules.Meaning;
import com.trackit.tables.MatchedFile;

import java.util.ArrayList;
import java.util.List;

/**
 * What a column of any bank's statement can be, and what the word that tells money in from money out can mean. The words
 * are how banks usually write it, in English and in Polish, and only guess: the user sees them and can choose others.
 * The web app has a name for each (lib/matching.ts).
 */
final class StatementFields {

    static final String DATE = "DATE";
    static final String MADE_ON = "MADE_ON";
    static final String AMOUNT = "AMOUNT";
    static final String MONEY_IN = "MONEY_IN";
    static final String MONEY_OUT = "MONEY_OUT";
    static final String KIND = "KIND";
    static final String CURRENCY = "CURRENCY";
    static final String OTHER_PARTY = "OTHER_PARTY";
    static final String OTHER_ACCOUNT = "OTHER_ACCOUNT";
    static final String DESCRIPTION = "DESCRIPTION";
    static final String BALANCE = "BALANCE";

    enum Kind { IN, OUT, BY_SIGN, SKIP }

    static final MatchRules RULES = new MatchRules(List.of(
            Field.date(DATE, "booking date", "posting date", "posted date", "date posted", "data księgowania", "data zaksięgowania",
                    "completed date", "date", "data", "data operacji", "data transakcji", "transaction date", "value date", "data waluty"),
            Field.date(MADE_ON, "transaction date", "data transakcji", "data operacji", "started date", "value date", "data waluty"),
            Field.number(MONEY_IN, "money in", "paid in", "credit", "credit amount", "deposits", "uznania", "uznanie", "wpływy",
                    "kwota uznania", "ma"),
            Field.number(MONEY_OUT, "money out", "paid out", "debit", "debit amount", "withdrawals", "obciążenia", "obciążenie",
                    "wydatki", "kwota obciążenia", "winien"),
            Field.number(BALANCE, "balance", "saldo", "saldo po operacji", "saldo po transakcji", "running balance"),
            Field.number(AMOUNT, "amount", "kwota", "kwota operacji", "kwota transakcji", "transaction amount", "value", "wartość"),
            Field.text(CURRENCY, "currency", "waluta", "ccy"),
            Field.text(KIND, "credit debit", "debit credit", "direction", "type", "transaction type", "strona", "typ", "rodzaj",
                    "typ operacji", "typ transakcji", "rodzaj operacji", "rodzaj transakcji", "status"),
            Field.text(OTHER_ACCOUNT, "counterparty account", "account number", "iban", "numer konta", "nr konta", "numer rachunku",
                    "nr rachunku", "rachunek"),
            Field.text(OTHER_PARTY, "payee", "counterparty", "merchant", "beneficiary", "recipient", "name", "nadawca odbiorca",
                    "odbiorca nadawca", "kontrahent", "nazwa", "odbiorca", "nadawca"),
            Field.texts(DESCRIPTION, "description", "details", "reference", "memo", "narrative", "opis", "tytuł", "tytułem",
                    "opis operacji", "opis transakcji", "szczegóły", "typ operacji", "typ transakcji", "rodzaj operacji")),
            KIND,
            List.of(Meaning.of("IN", "in", "credit", "cr", "crdt", "uznanie", "wpływ", "ma", "c"),
                    Meaning.of("OUT", "out", "debit", "dr", "dbit", "obciążenie", "wydatek", "wn", "d"),
                    Meaning.of("SKIP", "pending", "declined", "reverted", "oczekująca", "oczekujące", "odrzucona", "odrzucone",
                            "w realizacji", "anulowana"),
                    Meaning.of("BY_SIGN")));

    private StatementFields() {
    }

    /** What still has to be matched, in the web app's words for it. */
    static List<String> missing(MatchedFile file) {
        List<String> missing = new ArrayList<>();
        if (!file.has(DATE)) missing.add(DATE);
        if (!file.has(AMOUNT) && !file.has(MONEY_IN) && !file.has(MONEY_OUT)) missing.add(AMOUNT);
        return missing;
    }
}

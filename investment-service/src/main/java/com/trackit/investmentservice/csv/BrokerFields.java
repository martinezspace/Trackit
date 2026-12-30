package com.trackit.investmentservice.csv;

import com.trackit.tables.MatchRules;
import com.trackit.tables.MatchRules.Field;
import com.trackit.tables.MatchRules.Meaning;
import com.trackit.tables.MatchedFile;

import java.util.ArrayList;
import java.util.List;

/**
 * What a column of any broker's file can be, and what the kind of a row can mean. The words are how brokers usually
 * write it, in English and in Polish, and only guess: the user sees them and can choose others. The web app has a name
 * for each (lib/matching.ts).
 */
public final class BrokerFields {

    static final String DATE = "DATE";
    static final String TIME = "TIME";
    static final String KIND = "KIND";
    static final String ISIN = "ISIN";
    static final String TICKER = "TICKER";
    static final String NAME = "NAME";
    static final String QUANTITY = "QUANTITY";
    static final String PRICE = "PRICE";
    static final String PRICE_CURRENCY = "PRICE_CURRENCY";
    static final String AMOUNT = "AMOUNT";
    static final String CURRENCY = "CURRENCY";
    static final String FEE = "FEE";
    static final String TAX = "TAX";
    static final String ID = "ID";

    /** What a row can be. The ones that say "by sign" are told apart by a minus. */
    enum Kind {
        BUY, SELL, BUY_OR_SELL, DIVIDEND, INTEREST, DEPOSIT, WITHDRAWAL, DEPOSIT_OR_WITHDRAWAL, FEE, TAX,
        TRANSFER_IN, TRANSFER_OUT, CONVERSION, SKIP
    }

    public static final MatchRules RULES = new MatchRules(List.of(
            Field.date(DATE, "trade date", "transaction date", "execution date", "data transakcji", "data zawarcia",
                    "data realizacji", "data wykonania", "data operacji", "date", "data", "date time", "data i czas", "time",
                    "czas", "czas transakcji"),
            Field.text(TIME, "time", "czas", "godzina"),
            Field.text(KIND, "type", "transaction type", "action", "side", "transaction", "operation", "typ", "rodzaj",
                    "typ transakcji", "rodzaj transakcji", "typ operacji", "rodzaj operacji", "strona", "operacja", "k s",
                    "kupno sprzedaż", "buy sell"),
            Field.text(ISIN, "isin", "kod isin"),
            Field.text(TICKER, "ticker", "symbol", "ticker symbol", "skrót", "kod"),
            Field.text(NAME, "name", "instrument", "security", "company", "product", "asset", "instrument name", "nazwa",
                    "walor", "papier", "papier wartościowy", "nazwa instrumentu", "spółka", "fundusz", "fund"),
            Field.number(QUANTITY, "quantity", "shares", "units", "no of shares", "qty", "liczba", "ilość", "wolumen", "volume",
                    "liczba jednostek", "liczba sztuk"),
            Field.text(PRICE_CURRENCY, "price currency", "currency price share", "waluta ceny", "waluta kursu", "waluta notowania",
                    "waluta instrumentu"),
            Field.number(PRICE, "price", "price per share", "unit price", "price share", "cena", "kurs", "cena jednostkowa",
                    "wartość jednostki"),
            Field.number(AMOUNT, "net amount", "total", "total amount", "amount", "net value", "value", "proceeds", "kwota netto",
                    "kwota", "wartość transakcji", "wartość", "suma"),
            Field.text(CURRENCY, "currency", "waluta", "currency total", "ccy", "waluta rozliczenia", "account currency"),
            Field.number(FEE, "commission", "fee", "fees", "prowizja", "opłata", "opłaty", "koszty"),
            Field.number(TAX, "withholding tax", "tax", "podatek"),
            Field.text(ID, "transaction id", "trade id", "id", "order id", "reference", "numer transakcji", "nr transakcji",
                    "identyfikator", "numer zlecenia", "nr zlecenia")),
            KIND,
            //A tax on a dividend is a tax, so the order matters
            List.of(Meaning.of("TAX", "tax", "withholding tax", "podatek"),
                    Meaning.of("FEE", "fee", "commission", "prowizja", "opłata"),
                    Meaning.of("DIVIDEND", "dividend", "dividends", "dywidenda", "dywidendy", "distribution"),
                    Meaning.of("INTEREST", "interest", "odsetki"),
                    Meaning.of("TRANSFER_IN", "transfer in"),
                    Meaning.of("TRANSFER_OUT", "transfer out"),
                    Meaning.of("CONVERSION", "currency conversion", "conversion", "fx", "forex", "wymiana walut", "przewalutowanie"),
                    Meaning.of("BUY", "buy", "bought", "purchase", "kupno", "zakup", "nabycie", "k"),
                    Meaning.of("SELL", "sell", "sold", "sale", "sprzedaż", "zbycie", "odkupienie", "redemption", "s"),
                    Meaning.of("DEPOSIT", "deposit", "wpłata", "cash in", "top up", "zasilenie"),
                    Meaning.of("WITHDRAWAL", "withdrawal", "withdraw", "wypłata", "cash out"),
                    Meaning.of("DEPOSIT_OR_WITHDRAWAL", "transfer", "przelew"),
                    Meaning.of("BUY_OR_SELL", "trade", "transakcja"),
                    Meaning.of("SKIP")));

    private BrokerFields() {
    }

    /** What still has to be matched, in the web app's words for it. */
    public static List<String> missing(MatchedFile file) {
        List<String> missing = new ArrayList<>();
        if (!file.has(DATE)) missing.add(DATE);
        if (!file.has(KIND) && !file.has(QUANTITY)) missing.add(KIND);
        if (!file.has(AMOUNT) && !(file.has(QUANTITY) && file.has(PRICE))) missing.add(AMOUNT);
        return missing;
    }
}

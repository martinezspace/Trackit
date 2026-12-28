package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.statement.StatementCollector.Account;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.trackit.bankaccountservice.statement.StatementText.amount;
import static com.trackit.bankaccountservice.statement.StatementText.cell;
import static com.trackit.bankaccountservice.statement.StatementText.text;
import static com.trackit.bankaccountservice.statement.StatementText.wholeNumber;

/**
 * The CSV history from Bank Millennium, "Lista transakcji". It can hold several accounts, each row with its number,
 * or a card's partly hidden one. Money out and money in have a column each. Lines of a name or a description are
 * joined with a non-breaking space.
 */
@Component
public class MillenniumCsvParser implements StatementParser {

    private static final String ACCOUNT = "numer rachunku/karty";
    //How a card payment ends: the country and the day, broken up by the end of a line: "WARSZAWA P OL 2026-12-01"
    private static final Pattern CARD_END = Pattern.compile(
            "^(.*?)[^\\p{L}\\d]+\\p{Lu}[^\\p{L}\\d]?\\p{Lu}[^\\p{L}\\d]?\\p{Lu}[^\\p{L}\\d]*(\\d{4}-\\d{2}-\\d{2})$", Pattern.DOTALL);

    @Override
    public StatementFormat format() {
        return StatementFormat.MILLENNIUM_CSV;
    }

    @Override
    public boolean recognises(String file) {
        String header = file.lines().findFirst().orElse("").toLowerCase(Locale.ROOT);
        return header.contains(ACCOUNT) && header.contains("obciążenia") && header.contains("uznania");
    }

    @Override
    public List<ParsedStatement> parse(String file) {
        List<CSVRecord> records = StatementText.records(file, StatementText.commaOrTab(file));
        Map<String, Integer> columns = StatementText.columns(records.getFirst());
        int accountAt = columns.get(ACCOUNT);
        //A debit card's payments are on the account, so with one account in the file they are on that one
        List<String> numbers = records.stream().skip(1).map(record -> wholeNumber(cell(record, accountAt)))
                .filter(Objects::nonNull).distinct().toList();

        StatementCollector accounts = new StatementCollector(null);
        for (int i = 1; i < records.size(); i++) {
            CSVRecord record = records.get(i);
            if (StatementText.isEmpty(record)) continue;
            try {
                String currency = cell(record, columns.getOrDefault("waluta", -1));
                if (currency.length() != 3) throw new NumberFormatException();
                String number = wholeNumber(cell(record, accountAt));
                if (number == null && numbers.size() == 1) number = numbers.getFirst();
                Account account = new Account(number, number == null ? text(cell(record, accountAt)) : null, currency);

                String out = cell(record, columns.get("obciążenia"));
                String balance = cell(record, columns.getOrDefault("saldo", -1));
                String description = cell(record, columns.getOrDefault("opis", -1));
                String party = cell(record, columns.getOrDefault("odbiorca/zleceniodawca", -1));
                Matcher card = CARD_END.matcher(description);
                boolean isCard = party.isEmpty() && card.matches();
                LocalDate listedOn = LocalDate.parse(cell(record, columns.getOrDefault("data transakcji", -1)));
                String booked = cell(record, columns.getOrDefault("data rozliczenia", -1));
                accounts.add(account, new StatementRow(i + 1, booked.isEmpty() ? listedOn : LocalDate.parse(booked),
                        isCard ? LocalDate.parse(card.group(2)) : listedOn,
                        text((cell(record, columns.getOrDefault("rodzaj transakcji", -1)) + " " + description).replace('\u00a0', ' ')),
                        isCard ? shop(card.group(1)) : otherParty(party),
                        wholeNumber(cell(record, columns.getOrDefault("na konto/z konta", -1))),
                        //Some files write what went out with a minus and some without
                        out.isEmpty() ? amount(cell(record, columns.get("uznania"))) : amount(out).abs().negate(),
                        balance.isEmpty() ? null : amount(balance)));
            } catch (DateTimeParseException | NumberFormatException e) {
                accounts.failed(i + 1, StatementText.UNREADABLE);
            }
        }
        return accounts.statements();
    }

    //The name is on the first line, an address on the ones after it
    private static String otherParty(String party) {
        return text(party.split("\u00a0")[0]);
    }

    //Without the town, which is the last word
    private static String shop(String place) {
        String plain = text(place.replace('\u00a0', ' '));
        if (plain == null) return null;
        int town = plain.lastIndexOf(' ');
        return town > 0 ? plain.substring(0, town) : plain;
    }
}

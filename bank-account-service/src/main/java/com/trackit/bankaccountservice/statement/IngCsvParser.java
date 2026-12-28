package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.statement.StatementCollector.Account;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.trackit.bankaccountservice.statement.StatementText.accountNumber;
import static com.trackit.bankaccountservice.statement.StatementText.amount;
import static com.trackit.bankaccountservice.statement.StatementText.cell;
import static com.trackit.bankaccountservice.statement.StatementText.text;

/**
 * The CSV history from ING Bank Śląski, "Lista transakcji". The chosen accounts and their numbers are listed before
 * the table, and each row names its account. Several columns are called "Waluta", each after the amount it's for.
 * Quotes inside a cell aren't escaped: "SHOP "NAME" MIASTO".
 */
@Component
public class IngCsvParser implements StatementParser {

    private static final String TABLE = "data transakcji";
    private static final String AMOUNT = "kwota transakcji (waluta rachunku)";

    @Override
    public StatementFormat format() {
        return StatementFormat.ING_CSV;
    }

    @Override
    public boolean recognises(String file) {
        return file.lines().map(line -> line.toLowerCase(Locale.ROOT)).anyMatch(line -> line.contains(TABLE) && line.contains(AMOUNT));
    }

    @Override
    public List<ParsedStatement> parse(String file) {
        List<CSVRecord> records = StatementText.records(withQuotesEscaped(file), ';');
        int header = StatementText.lineOf(records, TABLE);
        Map<String, Integer> columns = StatementText.columns(records.get(header));
        Map<String, String> numbers = numbers(records.subList(0, header));

        StatementCollector accounts = new StatementCollector(null);
        for (int i = header + 1; i < records.size(); i++) {
            CSVRecord record = records.get(i);
            //What the bank writes under the table is in one cell
            if (record.stream().filter(value -> !value.isBlank()).count() < 3) continue;
            try {
                int amountAt = columns.get(AMOUNT);
                String currency = cell(record, amountAt + 1);
                Account account = account(cell(record, columns.getOrDefault("konto", -1)), numbers, currency.isEmpty() ? "PLN" : currency);
                String value = cell(record, amountAt);
                String booked = cell(record, columns.getOrDefault("data księgowania", -1));
                //Only held for now. The payment comes with a day and an amount once it's settled.
                if (value.isEmpty() || booked.isEmpty() && columns.containsKey("data księgowania")) {
                    accounts.pending(account);
                    continue;
                }
                if (account.currency().length() != 3) throw new NumberFormatException();
                LocalDate madeOn = LocalDate.parse(cell(record, 0));
                String balance = cell(record, columns.getOrDefault("saldo po transakcji", -1));
                accounts.add(account, new StatementRow(i + 1, booked.isEmpty() ? madeOn : LocalDate.parse(booked), madeOn,
                        text(cell(record, columns.getOrDefault("tytuł", -1))),
                        StatementText.firstPart(cell(record, columns.getOrDefault("dane kontrahenta", -1))),
                        accountNumber(cell(record, columns.getOrDefault("nr rachunku", -1))),
                        amount(value), balance.isEmpty() ? null : amount(balance)));
            } catch (DateTimeParseException | NumberFormatException e) {
                accounts.failed(i + 1, StatementText.UNREADABLE);
            }
        }
        return accounts.statements();
    }

    private static Account account(String name, Map<String, String> numbers, String currency) {
        String number = numbers.get(name);
        if (number == null && numbers.values().stream().distinct().count() == 1) number = numbers.values().iterator().next();
        return new Account(number, number == null ? text(name) : null, currency);
    }

    //A cell ends only where a separator or the end of the line follows the quote
    private static String withQuotesEscaped(String file) {
        StringBuilder escaped = new StringBuilder(file.length());
        boolean inside = false;
        for (int i = 0; i < file.length(); i++) {
            char each = file.charAt(i);
            escaped.append(each);
            if (each != '"') continue;
            if (!inside) {
                inside = i == 0 || ";\n".indexOf(file.charAt(i - 1)) >= 0;
            } else if (i + 1 == file.length() || ";\r\n".indexOf(file.charAt(i + 1)) >= 0) {
                inside = false;
            } else {
                escaped.append(each);
            }
        }
        return escaped.toString();
    }

    //By every other thing its line says, one of which is the name used in the table. The list can add the currency
    //to it: "Konto (PLN)" there is "Konto" in the table.
    private static Map<String, String> numbers(List<CSVRecord> before) {
        Map<String, String> numbers = new HashMap<>();
        for (CSVRecord line : before) {
            String number = line.stream().map(StatementText::polishNumberIn).filter(found -> found != null).findFirst().orElse(null);
            if (number == null) continue;
            line.stream().map(String::strip).filter(value -> !value.isEmpty()).forEach(value -> numbers.put(value, number));
        }
        Map<String, String> withoutCurrency = new HashMap<>();
        Set<String> ambiguous = new HashSet<>();
        numbers.forEach((name, number) -> {
            String plain = name.replaceFirst(" \\([A-Z]{3}\\)$", "");
            String other = withoutCurrency.put(plain, number);
            if (other != null && !other.equals(number)) ambiguous.add(plain);
        });
        ambiguous.forEach(withoutCurrency::remove);
        withoutCurrency.forEach(numbers::putIfAbsent);
        return numbers;
    }
}

package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.category.Payees;
import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.statement.StatementCollector.Account;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import static com.trackit.bankaccountservice.statement.StatementText.accountNumber;
import static com.trackit.bankaccountservice.statement.StatementText.amount;
import static com.trackit.bankaccountservice.statement.StatementText.cell;
import static com.trackit.bankaccountservice.statement.StatementText.text;

/**
 * mBank's two CSV files, both with a description of what was exported before the table:
 * the list of operations ("Lista operacji"), which can hold several accounts, has no balances and puts everything
 * about a payment into one text, and the monthly statement ("Zestawienie operacji") of one account.
 */
@Component
public class MbankCsvParser implements StatementParser {

    private static final String TABLE = "#data operacji";
    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");
    //A card payment that can still change its day and amount
    private static final Pattern PENDING = Pattern.compile("transakcja nierozliczona", Pattern.CASE_INSENSITIVE);
    //Says what kind of payment it is, before the other party
    private static final Pattern KIND_FIRST = Pattern.compile("(przelew|blik) .*", Pattern.CASE_INSENSITIVE);

    @Override
    public StatementFormat format() {
        return StatementFormat.MBANK_CSV;
    }

    @Override
    public boolean recognises(String file) {
        return file.lines().map(line -> line.toLowerCase(Locale.ROOT)).anyMatch(line -> line.startsWith(TABLE) && line.contains("#kwota"));
    }

    @Override
    public List<ParsedStatement> parse(String file) {
        List<CSVRecord> records = StatementText.records(file, ';');
        int header = StatementText.lineOf(records, TABLE);
        Map<String, Integer> columns = columns(records.get(header));
        List<CSVRecord> before = records.subList(0, header);
        List<String> numbers = numbers(before);
        String currency = below(before, "#waluta");

        StatementCollector accounts = new StatementCollector(Payees.of(below(before, "#klient"), null));
        for (int i = header + 1; i < records.size(); i++) {
            CSVRecord record = records.get(i);
            //The closing balance, and what the bank writes under the table
            if (cell(record, 0).isEmpty() || record.stream().filter(value -> !value.isBlank()).count() < 3) continue;
            try {
                add(accounts, i + 1, record, columns, numbers, currency);
            } catch (DateTimeParseException | NumberFormatException e) {
                accounts.failed(i + 1, StatementText.UNREADABLE);
            }
        }
        return accounts.statements();
    }

    private static void add(StatementCollector accounts, int rowNumber, CSVRecord record, Map<String, Integer> columns,
                            List<String> numbers, String fileCurrency) {
        String value = cell(record, columns.getOrDefault("kwota", -1));
        String ending = value.substring(Math.max(0, value.length() - 3));
        String currency = CURRENCY.matcher(ending).matches() ? ending : fileCurrency;
        if (currency == null || !CURRENCY.matcher(currency).matches()) currency = "PLN";
        Account account = account(cell(record, columns.getOrDefault("rachunek", -1)), numbers, currency);

        String operation = cell(record, columns.getOrDefault("opis operacji", -1));
        if (PENDING.matcher(operation).find()) {
            accounts.pending(account);
            return;
        }
        LocalDate madeOn = LocalDate.parse(cell(record, 0));
        String booked = cell(record, columns.getOrDefault("data księgowania", -1));
        LocalDate bookedOn = booked.isEmpty() ? madeOn : LocalDate.parse(booked);
        String balance = cell(record, columns.getOrDefault("saldo po operacji", -1));
        boolean statement = columns.containsKey("nadawca/odbiorca");
        accounts.add(account, new StatementRow(rowNumber, bookedOn, madeOn,
                statement ? text(operation + " " + cell(record, columns.getOrDefault("tytuł", -1))) : text(operation),
                statement ? StatementText.firstPart(cell(record, columns.get("nadawca/odbiorca"))) : otherParty(operation),
                statement ? accountNumber(cell(record, columns.getOrDefault("numer konta", -1))) : StatementText.polishNumberIn(operation),
                amount(value), balance.isEmpty() ? null : amount(balance)));
    }

    //The list names an account and hides the middle of its number: "eKonto 1234 ... 5678"
    private static Account account(String name, List<String> numbers, String currency) {
        String digits = name.replaceAll("\\D", "");
        List<String> fitting = digits.length() < 4 ? numbers
                : numbers.stream().filter(number -> number.endsWith(digits.substring(digits.length() - 4))).toList();
        if (fitting.size() == 1) return new Account(fitting.getFirst(), null, currency);
        return new Account(null, text(name), currency);
    }

    //Everything is in one text, its parts padded with spaces: "JAN NOWAK UL. PROSTA 1 00-001 MIASTO, title  PRZELEW
    //ZEWNĘTRZNY PRZYCHODZĄCY  11109010...", "SHOP 12  /MIASTO  ZAKUP PRZY UŻYCIU KARTY"
    private static String otherParty(String operation) {
        List<String> parts = new ArrayList<>(List.of(operation.split("\\s{2,}")));
        if (parts.size() < 2) return null;
        if (KIND_FIRST.matcher(parts.getFirst()).matches() && !parts.getFirst().contains(",")) parts.removeFirst();
        return text(parts.getFirst().split(",")[0]);
    }

    private static Map<String, Integer> columns(CSVRecord header) {
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            columns.putIfAbsent(header.get(i).strip().replaceFirst("^#", "").toLowerCase(Locale.ROOT), i);
        }
        return columns;
    }

    private static List<String> numbers(List<CSVRecord> before) {
        return before.stream().flatMap(CSVRecord::stream).map(StatementText::polishNumberIn)
                .filter(number -> number != null).distinct().toList();
    }

    //What the file says about itself is under its name
    private static String below(List<CSVRecord> before, String name) {
        for (int i = 0; i + 1 < before.size(); i++) {
            String title = cell(before.get(i), 0).toLowerCase(Locale.ROOT);
            if (title.equals(name) || title.equals(name + ":")) return text(cell(before.get(i + 1), 0));
        }
        return null;
    }
}

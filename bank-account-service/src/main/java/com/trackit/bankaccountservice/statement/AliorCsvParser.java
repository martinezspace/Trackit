package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.statement.StatementCollector.Account;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.trackit.bankaccountservice.statement.StatementText.amount;
import static com.trackit.bankaccountservice.statement.StatementText.cell;
import static com.trackit.bankaccountservice.statement.StatementText.text;
import static com.trackit.bankaccountservice.statement.StatementText.wholeNumber;

/**
 * The CSV history from Alior Bank, "Historia operacji". A line with what was searched for comes first. Each row has a
 * sender and a recipient: the user is the sender when money left and the recipient when it arrived. A file can hold
 * several accounts, also a credit line's, and has no balances.
 */
@Component
public class AliorCsvParser implements StatementParser {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final String TABLE = "data transakcji";
    private static final String AMOUNT = "kwota w walucie rachunku";
    private static final String SENDER = "nazwa nadawcy";
    private static final String RECIPIENT = "nazwa odbiorcy";
    private static final String FROM = "numer rachunku nadawcy";
    private static final String TO = "numer rachunku odbiorcy";

    @Override
    public StatementFormat format() {
        return StatementFormat.ALIOR_CSV;
    }

    @Override
    public boolean recognises(String file) {
        return file.lines().limit(5).map(line -> line.toLowerCase(Locale.ROOT))
                .anyMatch(line -> line.contains(TABLE) && line.contains(AMOUNT) && line.contains(FROM));
    }

    @Override
    public List<ParsedStatement> parse(String file) {
        List<CSVRecord> records = StatementText.records(file, ';');
        int header = StatementText.lineOf(records, TABLE);
        Map<String, Integer> columns = StatementText.columns(records.get(header));

        StatementCollector accounts = new StatementCollector(owner(records.subList(header + 1, records.size()), columns));
        for (int i = header + 1; i < records.size(); i++) {
            CSVRecord record = records.get(i);
            if (StatementText.isEmpty(record)) continue;
            try {
                BigDecimal amount = amount(cell(record, columns.get(AMOUNT)));
                String currency = cell(record, columns.getOrDefault("waluta rachunku", -1));
                if (currency.length() != 3) throw new NumberFormatException();
                boolean out = amount.signum() < 0;
                LocalDate madeOn = LocalDate.parse(cell(record, 0), DAY);
                String booked = cell(record, columns.getOrDefault("data księgowania", -1));
                accounts.add(new Account(wholeNumber(cell(record, columns.get(out ? FROM : TO))), null, currency),
                        new StatementRow(i + 1, booked.isEmpty() ? madeOn : LocalDate.parse(booked, DAY), madeOn,
                                text(cell(record, columns.getOrDefault("szczegóły transakcji", -1))),
                                StatementText.firstPart(cell(record, columns.getOrDefault(out ? RECIPIENT : SENDER, -1))),
                                wholeNumber(cell(record, columns.get(out ? TO : FROM))), amount, null));
            } catch (DateTimeParseException | NumberFormatException e) {
                accounts.failed(i + 1, StatementText.UNREADABLE);
            }
        }
        return accounts.statements();
    }

    //The name most often on the user's own side
    private static String owner(List<CSVRecord> rows, Map<String, Integer> columns) {
        Map<String, Integer> names = new HashMap<>();
        for (CSVRecord row : rows) {
            boolean out = cell(row, columns.get(AMOUNT)).startsWith("-");
            String name = text(cell(row, columns.getOrDefault(out ? SENDER : RECIPIENT, -1)));
            if (name != null) names.merge(name, 1, Integer::sum);
        }
        return names.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
}

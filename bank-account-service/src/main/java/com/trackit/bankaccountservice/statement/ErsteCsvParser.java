package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.category.Payees;
import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.statement.ParsedStatement.RowFailure;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Erste Bank Polska's (before 2026 Santander's) CSV history, one file per account, without a header.
 * The first line describes the account: the day of the export, the first day covered, the account number,
 * the owner's name and address, the currency and two balances. Then one line per transaction, newest first:
 * booked on, made on, description, other party, its account, amount, balance after, and a number that only
 * counts the rows of this file.
 */
@Component
public class ErsteCsvParser implements StatementParser {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final Pattern POLISH_NUMBER = Pattern.compile("\\d{26}");
    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");
    private static final int COLUMNS = 9;

    @Override
    public StatementFormat format() {
        return StatementFormat.ERSTE_CSV;
    }

    @Override
    public ParsedStatement parse(InputStream file) {
        List<CSVRecord> records = read(file);
        if (records.isEmpty()) throw new StatementFormatException("The file is empty");

        CSVRecord account = records.getFirst();
        String number = account.size() > 2 ? account.get(2).replaceAll("[^0-9]", "") : "";
        String currency = account.size() > 4 ? account.get(4).trim() : "";
        if (account.size() != COLUMNS || !POLISH_NUMBER.matcher(number).matches() || !CURRENCY.matcher(currency).matches()) {
            throw new StatementFormatException("This isn't an Erste statement: its first line doesn't name an account");
        }

        List<StatementRow> rows = new ArrayList<>();
        List<RowFailure> failed = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            CSVRecord record = records.get(i);
            int rowNumber = i + 1;
            if (record.size() != COLUMNS) {
                failed.add(new RowFailure(rowNumber, "This row doesn't have the 9 columns of an Erste statement"));
                continue;
            }
            try {
                rows.add(new StatementRow(rowNumber, day(record.get(0)), day(record.get(1)), text(record.get(2)),
                        text(record.get(3)), accountNumber(record.get(4)), amount(record.get(5)), amount(record.get(6))));
            } catch (DateTimeParseException | NumberFormatException e) {
                failed.add(new RowFailure(rowNumber, "A date or an amount in this row can't be read"));
            }
        }
        //Newest first in the file
        return new ParsedStatement("PL" + number, Payees.of(account.get(3), null), currency, rows.reversed(), failed);
    }

    private static List<CSVRecord> read(InputStream file) {
        //Quotes in names aren't escaped, as in "Firma" sp. z o.o., so text may follow a closing quote
        try (Reader reader = new InputStreamReader(file, StandardCharsets.UTF_8)) {
            return CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(true).setTrailingData(true).get()
                    .parse(reader).getRecords();
        } catch (IOException | IllegalStateException | java.io.UncheckedIOException e) {
            throw new StatementFormatException("The file can't be read as CSV");
        }
    }

    private static LocalDate day(String value) {
        return LocalDate.parse(value.trim(), DAY);
    }

    //Spaces, also non-breaking ones, may group thousands
    private static BigDecimal amount(String value) {
        return new BigDecimal(value.replaceAll("[\\s\\u00a0]", "").replace(',', '.'));
    }

    private static String text(String value) {
        String trimmed = value.strip().replaceAll("\\s+", " ");
        return trimmed.isEmpty() ? null : trimmed;
    }

    //Polish numbers are written in groups, sometimes with the country first or an apostrophe that keeps
    //a spreadsheet from reading them as a number
    private static String accountNumber(String value) {
        String compact = value.replaceAll("[\\s\\u00a0']", "");
        if (compact.isEmpty()) return null;
        if (compact.matches("\\d{26}")) return "PL" + compact;
        return compact.length() > 34 ? compact.substring(0, 34) : compact;
    }
}

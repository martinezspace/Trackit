package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.category.Payees;
import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.statement.ParsedStatement.RowFailure;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static com.trackit.bankaccountservice.statement.StatementText.accountNumber;
import static com.trackit.bankaccountservice.statement.StatementText.amount;
import static com.trackit.bankaccountservice.statement.StatementText.text;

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
    public boolean recognises(String file) {
        List<CSVRecord> firstLine = StatementText.records(file.lines().findFirst().orElse(""), ',');
        if (firstLine.isEmpty() || firstLine.getFirst().size() != COLUMNS) return false;
        CSVRecord account = firstLine.getFirst();
        return POLISH_NUMBER.matcher(numberOf(account)).matches() && CURRENCY.matcher(account.get(4).trim()).matches();
    }

    @Override
    public List<ParsedStatement> parse(String file) {
        List<CSVRecord> records = StatementText.records(file, ',');
        CSVRecord account = records.getFirst();

        List<StatementRow> rows = new ArrayList<>();
        List<RowFailure> failed = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            CSVRecord record = records.get(i);
            if (StatementText.isEmpty(record)) continue;
            int rowNumber = i + 1;
            if (record.size() != COLUMNS) {
                failed.add(new RowFailure(rowNumber, "This row doesn't have the 9 columns of an Erste statement"));
                continue;
            }
            try {
                rows.add(new StatementRow(rowNumber, day(record.get(0)), day(record.get(1)), text(record.get(2)),
                        text(record.get(3)), accountNumber(record.get(4)), amount(record.get(5)), amount(record.get(6))));
            } catch (DateTimeParseException | NumberFormatException e) {
                failed.add(new RowFailure(rowNumber, StatementText.UNREADABLE));
            }
        }
        //Newest first in the file
        return List.of(new ParsedStatement("PL" + numberOf(account), null, Payees.of(account.get(3), null),
                account.get(4).trim(), rows.reversed(), failed, 0));
    }

    private static String numberOf(CSVRecord account) {
        return account.get(2).replaceAll("[^0-9]", "");
    }

    private static LocalDate day(String value) {
        return LocalDate.parse(value.trim(), DAY);
    }
}

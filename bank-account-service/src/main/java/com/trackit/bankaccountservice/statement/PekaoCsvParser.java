package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.statement.StatementCollector.Account;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.trackit.bankaccountservice.statement.StatementText.amount;
import static com.trackit.bankaccountservice.statement.StatementText.cell;
import static com.trackit.bankaccountservice.statement.StatementText.text;
import static com.trackit.bankaccountservice.statement.StatementText.wholeNumber;

/**
 * The CSV history from Bank Pekao. Each row names the account the money came from and the one it went to, so the
 * user's own is the first when money left and the second when it arrived. There are no balances.
 */
@Component
public class PekaoCsvParser implements StatementParser {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String FROM = "rachunek źródłowy";
    private static final String TO = "rachunek docelowy";

    @Override
    public StatementFormat format() {
        return StatementFormat.PEKAO_CSV;
    }

    @Override
    public boolean recognises(String file) {
        String header = file.lines().findFirst().orElse("").toLowerCase(Locale.ROOT);
        return header.contains(FROM) && header.contains(TO) && header.contains("kwota operacji");
    }

    @Override
    public List<ParsedStatement> parse(String file) {
        List<CSVRecord> records = StatementText.records(file, ';');
        Map<String, Integer> columns = StatementText.columns(records.getFirst());
        StatementCollector accounts = new StatementCollector(null);
        for (int i = 1; i < records.size(); i++) {
            CSVRecord record = records.get(i);
            if (StatementText.isEmpty(record)) continue;
            try {
                BigDecimal amount = amount(cell(record, columns.get("kwota operacji")));
                String currency = cell(record, columns.getOrDefault("waluta", -1));
                if (currency.length() != 3) throw new NumberFormatException();
                boolean out = amount.signum() < 0;
                Account account = new Account(wholeNumber(cell(record, columns.get(out ? FROM : TO))), null, currency);
                String made = cell(record, columns.getOrDefault("data waluty", -1));
                String kind = cell(record, columns.getOrDefault("typ operacji", -1));
                accounts.add(account, new StatementRow(i + 1, LocalDate.parse(cell(record, columns.getOrDefault("data księgowania", -1)), DAY),
                        made.isEmpty() ? null : LocalDate.parse(made, DAY),
                        text(kind + " " + cell(record, columns.getOrDefault("tytułem", -1))),
                        StatementText.firstPart(cell(record, columns.getOrDefault("nadawca / odbiorca", -1))),
                        wholeNumber(cell(record, columns.get(out ? TO : FROM))), amount, null));
            } catch (DateTimeParseException | NumberFormatException e) {
                accounts.failed(i + 1, StatementText.UNREADABLE);
            }
        }
        return accounts.statements();
    }
}

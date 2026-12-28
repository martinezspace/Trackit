package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.statement.StatementCollector.Account;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import static com.trackit.bankaccountservice.statement.StatementText.amount;
import static com.trackit.bankaccountservice.statement.StatementText.cell;
import static com.trackit.bankaccountservice.statement.StatementText.text;

/**
 * Revolut's account statement. It has no account number: an account is a product, such as Current or Savings, in one
 * currency, and a file can hold several. The header follows the app's language, so columns are known by their place:
 * type, product, started, completed, description, amount, fee, currency, state, balance.
 */
@Component
public class RevolutCsvParser implements StatementParser {

    private static final Set<String> HEADERS = Set.of(
            "type,product,started date,completed date,description,amount,fee,currency,state,balance",
            "rodzaj,produkt,data rozpoczęcia,data zakończenia,opis,kwota,opłata,waluta,state,saldo",
            "rodzaj,produkt,data rozpoczęcia,data zrealizowania,opis,kwota,opłata,waluta,state,saldo");
    private static final Set<String> SETTLED = Set.of("COMPLETED", "ZAKOŃCZONO");
    private static final Set<String> NEVER_HAPPENED = Set.of("REVERTED", "DECLINED", "FAILED", "COFNIĘTO");
    private static final Set<String> WAITING = Set.of("PENDING", "OCZEKUJĄCE");
    private static final Pattern PERSON = Pattern.compile("^(?i:transfer to|transfer from|payment from|to|from) (?=\\p{Lu})");

    @Override
    public StatementFormat format() {
        return StatementFormat.REVOLUT_CSV;
    }

    @Override
    public boolean recognises(String file) {
        return HEADERS.contains(file.lines().findFirst().orElse("").strip().toLowerCase(Locale.ROOT));
    }

    @Override
    public List<ParsedStatement> parse(String file) {
        List<CSVRecord> records = StatementText.records(file, ',');
        StatementCollector accounts = new StatementCollector(null);
        for (int i = 1; i < records.size(); i++) {
            CSVRecord record = records.get(i);
            if (StatementText.isEmpty(record)) continue;
            Account account = new Account(null, cell(record, 1), cell(record, 7));
            String state = cell(record, 8).toUpperCase(Locale.ROOT);
            if (NEVER_HAPPENED.contains(state)) continue;
            if (WAITING.contains(state)) {
                accounts.pending(account);
                continue;
            }
            if (!SETTLED.contains(state)) {
                accounts.failed(i + 1, "TrackIt doesn't know this payment's state");
                continue;
            }
            try {
                if (account.currency().length() != 3) throw new NumberFormatException();
                String fee = cell(record, 6);
                //The balance goes down by both
                BigDecimal amount = amount(cell(record, 5)).subtract(fee.isEmpty() ? BigDecimal.ZERO : amount(fee));
                String balance = cell(record, 9);
                String description = text(cell(record, 4));
                accounts.add(account, new StatementRow(i + 1, day(cell(record, 3)), day(cell(record, 2)), description,
                        description == null ? null : text(PERSON.matcher(description).replaceFirst("")), null, amount,
                        balance.isEmpty() ? null : amount(balance)));
            } catch (DateTimeParseException | NumberFormatException e) {
                accounts.failed(i + 1, StatementText.UNREADABLE);
            }
        }
        return accounts.statements();
    }

    //With a time after it
    private static LocalDate day(String value) {
        return LocalDate.parse(value.length() > 10 ? value.substring(0, 10) : value);
    }
}

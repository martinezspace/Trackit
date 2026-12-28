package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.statement.ParsedStatement.RowFailure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Sorts a file's rows into its accounts. */
final class StatementCollector {

    //Either the number or the label is known
    record Account(String iban, String label, String currency) {
    }

    private static final class Rows {
        private final List<StatementRow> read = new ArrayList<>();
        private final List<RowFailure> failed = new ArrayList<>();
        private int pending;
    }

    private final Map<Account, Rows> accounts = new LinkedHashMap<>();
    private final List<RowFailure> failedAnywhere = new ArrayList<>();
    private final String owner;

    StatementCollector(String owner) {
        this.owner = owner;
    }

    void add(Account account, StatementRow row) {
        of(account).read.add(row);
    }

    void pending(Account account) {
        of(account).pending++;
    }

    //Whose row it is can't be told either
    void failed(int rowNumber, String reason) {
        failedAnywhere.add(new RowFailure(rowNumber, reason));
    }

    List<ParsedStatement> statements() {
        //One that only has payments still waiting isn't worth making yet
        accounts.values().removeIf(rows -> rows.read.isEmpty());
        if (accounts.isEmpty()) {
            throw new StatementFormatException(failedAnywhere.isEmpty() ? "The file has no transactions"
                    : "None of the file's rows could be read");
        }
        //They are shown once, with the first account
        accounts.values().iterator().next().failed.addAll(failedAnywhere);
        return accounts.entrySet().stream().map(entry -> {
            Account account = entry.getKey();
            Rows rows = entry.getValue();
            return new ParsedStatement(account.iban(), account.label(), owner, account.currency(),
                    StatementText.oldestFirst(rows.read), List.copyOf(rows.failed), rows.pending);
        }).toList();
    }

    private Rows of(Account account) {
        return accounts.computeIfAbsent(account, key -> new Rows());
    }
}

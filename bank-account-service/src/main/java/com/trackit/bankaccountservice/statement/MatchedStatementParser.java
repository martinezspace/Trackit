package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.statement.ParsedStatement.RowFailure;
import com.trackit.bankaccountservice.statement.StatementFields.Kind;
import com.trackit.tables.MatchedFile;
import com.trackit.tables.Row;
import com.trackit.tables.UnreadableValueException;
import com.trackit.tables.Values;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Turns the rows of a statement the user matched the columns of into payments of one account. */
final class MatchedStatementParser {

    static final String OTHER_CURRENCY = "This row is in another currency than the account";

    private MatchedStatementParser() {
    }

    /** @param currency the account's, or null to take the one most rows have. Złoty when none has any. */
    static ParsedStatement parse(MatchedFile file, String currency) {
        String accounts = currency != null ? currency : currencyOf(file);
        List<StatementRow> rows = new ArrayList<>();
        List<RowFailure> failed = new ArrayList<>();
        int leftOut = 0;
        for (Row row : file.rows()) {
            //Such as a line with the sum of all the others
            if (file.cell(row, StatementFields.DATE).isEmpty()) continue;
            Kind kind = file.meaning(row).map(Kind::valueOf).orElse(Kind.BY_SIGN);
            if (kind == Kind.SKIP) {
                leftOut++;
                continue;
            }
            try {
                String written = currencyIn(file, row);
                if (written != null && !written.equals(accounts)) {
                    failed.add(new RowFailure(row.number(), OTHER_CURRENCY));
                    continue;
                }
                BigDecimal amount = amount(file, row, kind);
                if (amount == null) {
                    failed.add(new RowFailure(row.number(), StatementText.UNREADABLE));
                    continue;
                }
                //Banks write notes between the payments, such as a changed interest rate
                if (amount.signum() == 0) continue;
                String account = file.text(row, StatementFields.OTHER_ACCOUNT);
                rows.add(new StatementRow(row.number(), file.dateTime(row, StatementFields.DATE).toLocalDate(),
                        day(file, row), shortened(file.text(row, StatementFields.DESCRIPTION), 1000),
                        shortened(file.text(row, StatementFields.OTHER_PARTY), 255),
                        account == null ? null : StatementText.wholeNumber(account), amount, file.number(row, StatementFields.BALANCE)));
            } catch (UnreadableValueException e) {
                failed.add(new RowFailure(row.number(), StatementText.UNREADABLE));
            }
        }
        return new ParsedStatement(null, null, null, accounts, StatementText.oldestFirst(rows), failed, leftOut);
    }

    private static LocalDate day(MatchedFile file, Row row) {
        LocalDateTime made = file.dateTime(row, StatementFields.MADE_ON);
        return made == null ? null : made.toLocalDate();
    }

    //Below zero when money left. Null when the row says nothing.
    private static BigDecimal amount(MatchedFile file, Row row, Kind kind) {
        BigDecimal in = file.number(row, StatementFields.MONEY_IN);
        BigDecimal out = file.number(row, StatementFields.MONEY_OUT);
        BigDecimal amount = file.number(row, StatementFields.AMOUNT);
        //Whether or not the column of what left has a minus
        if (in != null || out != null) {
            amount = (in == null ? BigDecimal.ZERO : in.abs()).subtract(out == null ? BigDecimal.ZERO : out.abs());
        }
        if (amount == null) return null;
        return switch (kind) {
            case IN -> amount.abs();
            case OUT -> amount.abs().negate();
            default -> amount;
        };
    }

    //In its own column, or next to an amount. Null when the row doesn't say.
    private static String currencyIn(MatchedFile file, Row row) {
        for (String field : List.of(StatementFields.CURRENCY, StatementFields.AMOUNT, StatementFields.MONEY_IN, StatementFields.MONEY_OUT)) {
            String currency = Values.currency(file.cell(row, field));
            if (currency != null) return currency;
        }
        return null;
    }

    static String currencyOf(MatchedFile file) {
        Map<String, Integer> counts = new HashMap<>();
        for (Row row : file.rows()) {
            String currency = currencyIn(file, row);
            if (currency != null) counts.merge(currency, 1, Integer::sum);
        }
        return counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("PLN");
    }

    private static String shortened(String text, int length) {
        return text == null || text.length() <= length ? text : text.substring(0, length);
    }
}

package com.trackit.bankaccountservice.statement;

import java.util.List;

/**
 * What a statement file says about one account.
 *
 * @param iban    the account's number, which is how TrackIt finds the account. Null when the file doesn't have it.
 * @param label   what the file calls the account, when it has no number. Null when it says nothing.
 * @param owner   whose account it is, null when the file doesn't say
 * @param rows    oldest first
 * @param failed  rows that couldn't be read, with why
 * @param pending payments that aren't settled yet, which are left out because they can still change
 */
public record ParsedStatement(String iban, String label, String owner, String currency, List<StatementRow> rows,
                              List<RowFailure> failed, int pending) {

    public record RowFailure(int rowNumber, String reason) {
    }
}

package com.trackit.bankaccountservice.statement;

import java.util.List;

/**
 * What a statement file says about one account.
 *
 * @param iban   the account's number, which is how TrackIt finds the account
 * @param rows   oldest first
 * @param failed rows that couldn't be read, with why
 */
public record ParsedStatement(String iban, String currency, List<StatementRow> rows, List<RowFailure> failed) {

    public record RowFailure(int rowNumber, String reason) {
    }
}

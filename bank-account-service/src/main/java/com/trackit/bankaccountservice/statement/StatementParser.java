package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.model.StatementFormat;

import java.util.List;

public interface StatementParser {

    StatementFormat format();

    /** Whether the file is this bank's, told by its header, so that the user doesn't have to say. */
    boolean recognises(String file);

    /** One for each account in the file. */
    List<ParsedStatement> parse(String file);
}

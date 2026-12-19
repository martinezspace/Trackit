package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.model.StatementFormat;

import java.io.InputStream;

public interface StatementParser {

    StatementFormat format();

    ParsedStatement parse(InputStream file);
}

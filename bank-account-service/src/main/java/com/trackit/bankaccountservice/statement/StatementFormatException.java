package com.trackit.bankaccountservice.statement;

//The whole file can't be read. The message never contains the file's values.
public class StatementFormatException extends RuntimeException {
    public StatementFormatException(String message) {
        super(message);
    }
}

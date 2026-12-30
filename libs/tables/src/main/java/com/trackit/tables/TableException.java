package com.trackit.tables;

/** Why a file, or the way its columns were matched, can't be used. The user sees it, so it never has the file's values. */
public class TableException extends RuntimeException {

    public TableException(String reason) {
        super(reason);
    }
}

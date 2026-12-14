package com.trackit.investmentservice.csv;

//The whole file can't be read. The message is shown to the user.
public class FileFormatException extends RuntimeException {

    public FileFormatException(String message) {
        super(message);
    }

    public FileFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}

package com.trackit.socialservice.exception;

//Another service couldn't be asked, so there's nothing true to show
public class UnavailableException extends RuntimeException {

    public UnavailableException(String message) {
        super(message);
    }
}

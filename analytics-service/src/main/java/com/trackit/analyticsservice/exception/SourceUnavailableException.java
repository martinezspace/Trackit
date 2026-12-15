package com.trackit.analyticsservice.exception;

// Another service couldn't be reached, so something was not refreshed
public class SourceUnavailableException extends RuntimeException {
    public SourceUnavailableException(String message) {
        super(message);
    }
}

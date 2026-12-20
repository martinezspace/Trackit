package com.trackit.bankaccountservice.connection;

/**
 * The provider or the bank refused or failed. The message is for the user and never contains what was sent.
 *
 * @param sessionEnded the consent is over, so the connection has to be made again
 */
public class ProviderException extends RuntimeException {

    private final boolean sessionEnded;

    public ProviderException(String message, boolean sessionEnded) {
        super(message);
        this.sessionEnded = sessionEnded;
    }

    public boolean sessionEnded() {
        return sessionEnded;
    }
}

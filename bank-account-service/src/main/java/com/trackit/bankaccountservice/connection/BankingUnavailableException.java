package com.trackit.bankaccountservice.connection;

//Connecting a bank isn't set up on this server
public class BankingUnavailableException extends RuntimeException {
    public BankingUnavailableException() {
        super("Connecting a bank isn't set up on this server");
    }
}

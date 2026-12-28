package com.trackit.bankaccountservice.connection;

//Enable Banking gives TrackIt only accounts linked there by hand, until there's a contract
public class ConnectingNotOpenException extends RuntimeException {
    public ConnectingNotOpenException() {
        super("Connecting a bank isn't open to everyone yet");
    }
}

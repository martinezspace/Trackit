package com.trackit.socialservice.model;

//How much of an account a partner sees. An account that isn't shared has none.
public enum HouseholdLevel {
    //An investment account whole: what's in it, with amounts
    HOLDINGS,
    //How much is on a bank account
    BALANCE,
    //The balance, and what's paid from the account
    PAYMENTS;

    public boolean isBank() {
        return this != HOLDINGS;
    }
}

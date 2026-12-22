package com.trackit.investmentservice.model;

public enum TransactionType {
    BUY,
    SELL,
    //Shares that arrived from another broker. The amount is what was once paid for them.
    TRANSFER_IN,
    //Shares that left for another broker. The amount is what was once paid for them.
    TRANSFER_OUT,
    //Money changed into another currency on the same account: what was given, and what it became
    CONVERSION_OUT,
    CONVERSION_IN,
    DIVIDEND,
    INTEREST,
    DEPOSIT,
    WITHDRAWAL,
    FEE,
    TAX
}

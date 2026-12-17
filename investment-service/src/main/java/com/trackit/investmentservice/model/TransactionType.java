package com.trackit.investmentservice.model;

public enum TransactionType {
    BUY,
    SELL,
    //Shares that arrived from another broker. The amount is what was once paid for them.
    TRANSFER_IN,
    DIVIDEND,
    INTEREST,
    DEPOSIT,
    WITHDRAWAL,
    FEE,
    TAX
}

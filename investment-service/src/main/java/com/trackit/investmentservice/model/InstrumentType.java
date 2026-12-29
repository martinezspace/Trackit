package com.trackit.investmentservice.model;

public enum InstrumentType {
    STOCK,
    ETF,
    BOND,
    TREASURY_BOND,  //Savings bonds such as EDO, one instrument for each series and day of purchase (bonds/)
    FUND,
    OTHER
}

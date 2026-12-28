package com.trackit.bankaccountservice.model;

//The kinds of statement file TrackIt can read
public enum StatementFormat {
    ERSTE_CSV("Erste"),
    MBANK_CSV("mBank"),
    PKO_CSV("PKO"),
    ING_CSV("ING"),
    REVOLUT_CSV("Revolut");

    private final String bank;

    StatementFormat(String bank) {
        this.bank = bank;
    }

    public String bank() {
        return bank;
    }
}

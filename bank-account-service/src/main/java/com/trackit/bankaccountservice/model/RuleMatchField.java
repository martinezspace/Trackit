package com.trackit.bankaccountservice.model;

public enum RuleMatchField {
    DESCRIPTION, // match against raw bank description field
    MERCHANT,    // match against merchant name field
    BOTH,        // match against either
    ACCOUNT,     // the other side's account number, written without spaces or a country code
    PAYEE        // who it's with, as Payees writes it, whatever the letter case
}

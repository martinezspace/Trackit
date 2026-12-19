package com.trackit.investmentservice.model;

public enum IssueKind {
    SKIPPED,    //understood, but not something TrackIt imports
    UNKNOWN,    //a kind of row the parser doesn't know, so the broker may have changed its file
    FAILED,     //should have been imported, but couldn't be read or saved
    MISMATCH    //after the import the account holds a different number of a share than the file lists
}

package com.trackit.bankaccountservice.model;

public enum IssueKind {
    //A row that couldn't be read or saved
    FAILED,
    //A row whose balance doesn't follow from the others, so something may be missing or misread
    MISMATCH
}

package com.trackit.investmentservice.model;

public enum IssueKind {
    SKIPPED,    //understood, but not something TrackIt imports
    FAILED      //should have been imported, but couldn't be read or saved
}

package com.trackit.socialservice.dto;

//Whether the user shares a household with someone. Never whether that person shares one with somebody else.
public enum PartnerState {
    NONE,
    //The user invited them, and they haven't answered
    INVITED,
    //They invited the user, who hasn't answered
    INVITED_YOU,
    PARTNER
}

package com.trackit.bankaccountservice.model;

public enum GoalKind {
    //Something the user saves for, such as a holiday, with an amount and maybe a day
    NAMED,
    //An amount to save every month: income without spending
    MONTHLY_SAVINGS,
    //Enough for a number of months of usual spending
    EMERGENCY_FUND,
    //Everything the user has, together
    NET_WORTH;

    //What's saved is in an account or typed in. For the others TrackIt knows it by itself.
    public boolean isPutAside() {
        return this == NAMED || this == EMERGENCY_FUND;
    }

    public boolean isOnlyOne() {
        return this == MONTHLY_SAVINGS || this == EMERGENCY_FUND;
    }
}

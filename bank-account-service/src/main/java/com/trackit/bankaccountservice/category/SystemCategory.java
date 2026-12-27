package com.trackit.bankaccountservice.category;

//The categories every user has, created by V3__banking_page.sql and V8__family_and_friends.sql. Their names are in the web app.
public enum SystemCategory {
    GROCERIES, EATING_OUT, TRANSPORT, HOUSING, BILLS, SHOPPING, HEALTH, ENTERTAINMENT, SUBSCRIPTIONS, TRAVEL, CASH,
    FEES, TAXES, OTHER_SPENDING,
    SALARY, REFUNDS, INTEREST, OTHER_INCOME,
    //Money sent to people is spending, and money received from them lowers it
    FAMILY_FRIENDS,
    INVESTING, OWN_TRANSFER
}

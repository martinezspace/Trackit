package com.trackit.investmentservice.model;

//What the law says about the money in it. The yearly limits and tax rules are in the web app for now.
public enum AccountType {
    BROKERAGE,
    IKE,
    IKZE,
    OKI,        //Osobiste Konto Inwestycyjne, from 2027
    PPK,
    PPE,
    EMPLOYEE_PLAN,  //Shares from an employer, such as an ESPP or RSUs at Fidelity
    OTHER;

    //Whether profits from sales and dividends are taxed in the year they happen (Belka, 19%).
    //The others are taxed later, such as IKZE when paid out, or not at all.
    public boolean taxedEachYear() {
        return this == BROKERAGE || this == EMPLOYEE_PLAN || this == OTHER;
    }
}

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
    OTHER
}

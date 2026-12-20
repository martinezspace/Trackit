package com.trackit.bankaccountservice.category;

//How a category counts in income and spending
public enum CategoryKind {
    SPENDING,
    INCOME,
    //Money put into investments or taken back: saved, not spent or earned
    INVESTING,
    //Between the user's own accounts: neither income nor spending
    TRANSFER;

    //A category's kind from its code. Categories without one are the user's own, which count by direction.
    public static CategoryKind of(String code, boolean inbound) {
        if (code != null) {
            if (code.equals(SystemCategory.OWN_TRANSFER.name())) return TRANSFER;
            if (code.equals(SystemCategory.INVESTING.name())) return INVESTING;
        }
        return inbound ? INCOME : SPENDING;
    }
}

package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.CategoryType;

//How a category counts in income and spending
public enum CategoryKind {
    //Money received in a spending category is money back, so it lowers the spending, down to 0 (BankSummaryService)
    SPENDING,
    INCOME,
    //Money put into investments or taken back: saved, not spent or earned
    INVESTING,
    //Between the user's own accounts: neither income nor spending
    TRANSFER;

    //Without a category, or in one for income, it counts by direction. TransactionRepository filters by the same.
    public static CategoryKind of(Category category, boolean inbound) {
        if (category != null) {
            String code = category.getCode();
            if (SystemCategory.OWN_TRANSFER.name().equals(code)) return TRANSFER;
            if (SystemCategory.INVESTING.name().equals(code)) return INVESTING;
            if (category.getType() == CategoryType.DEBIT || SystemCategory.FAMILY_FRIENDS.name().equals(code)) return SPENDING;
        }
        return inbound ? INCOME : SPENDING;
    }
}

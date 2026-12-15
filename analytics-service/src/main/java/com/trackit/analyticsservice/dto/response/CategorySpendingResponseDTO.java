package com.trackit.analyticsservice.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class CategorySpendingResponseDTO {

    private String currency;
    private List<AccountResponseDTO> accounts;
    private List<MonthDTO> months;          // oldest first, without gaps

    @Getter
    @Setter
    public static class MonthDTO {

        private String month;               // yyyy-MM
        private String total;               // the same as spending in the cashflow
        private List<CategoryDTO> categories;   // largest first
    }

    @Getter
    @Setter
    public static class CategoryDTO {

        private String id;                  // null for everything without a category
        private String name;
        private String color;
        private String amount;              // null if unknown, not 0
        private int transactionCount;
    }
}

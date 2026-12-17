package com.trackit.investmentservice.service;

import com.trackit.investmentservice.model.StockSplit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

//All splits of one instrument. Everything is counted in today's shares, so older numbers have to be converted.
record SplitHistory(List<StockSplit> splits) {

    //The split date itself already trades in new shares
    BigDecimal quantityToday(BigDecimal quantity, LocalDate date) {
        for (StockSplit split : splits) {
            if (split.getSplitDate().isAfter(date)) quantity = split.toNewQuantity(quantity);
        }
        return quantity;
    }

    BigDecimal priceToday(BigDecimal price, LocalDate date) {
        for (StockSplit split : splits) {
            if (split.getSplitDate().isAfter(date)) price = split.toNewPrice(price);
        }
        return price;
    }
}

package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//What the user has in one instrument today, in the main currency. Null amounts are unknown.
@Getter
@Setter
public class PositionResponseDTO {

    private String quantity;
    @Nullable private String value;
    @Nullable private String cost;              //Of what is still held, with fees
    @Nullable private String profit;            //If everything was sold at the newest price
    @Nullable private String profitPct;
    @Nullable private String realisedProfit;    //From earlier sales
    @Nullable private String dividends;         //After tax
    @Nullable private String realised;          //Sales and dividends, which are taxed as they happen
    @Nullable private String totalProfit;       //profit, realisedProfit and dividends together

    //Estimates of Belka tax on accounts taxed each year, see BelkaTax
    @Nullable private String taxThisYear;       //On this year's sales and dividends
    @Nullable private String taxIfSold;         //On the profit, if everything was sold at the newest price

    //Without fees, in the currency the instrument trades in
    @Nullable private String averagePrice;
    //The newest one, in the same currency as averagePrice
    @Nullable private String price;

    //Of the chosen accounts together, with their cash
    @Nullable private String sharePct;

    //Sold, but never bought as far as we know. Older files are missing when it isn't 0.
    private String soldWithoutPurchase;
}

package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.InstrumentPrice;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

//One instrument that is held on one account at the end of the period
@Getter
@Setter
public class PortfolioHoldingResponseDTO {

    private String instrumentId;
    private String name;
    @Nullable private String ticker;
    private String quantity;
    //Over the period, sold shares included
    private PerformanceResponseDTO performance;
    //What the shares held at the end of the period gained since they were bought, whatever the period, as brokers show
    //it. Without dividends and sold shares. Null when unknown.
    @Nullable private String heldProfit;
    @Nullable private String heldReturnPct;

    //At the end of the period, in the currency the instrument trades in
    @Nullable private String price;
    @Nullable private String priceCurrency;
    @Nullable private String priceDate;
    //MARKET, or TRADE when the newest known price is from your own last trade
    @Schema(implementation = InstrumentPrice.Source.class)
    @Nullable private String priceSource;
    //What one share that is still held cost, without fees, in the same currency as price
    @Nullable private String averagePrice;

    //The price of one share in the main currency on evenly spread days, for a small chart
    private List<String> trend;
}

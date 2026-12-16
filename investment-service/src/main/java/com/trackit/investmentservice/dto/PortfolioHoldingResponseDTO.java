package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.InstrumentPrice;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

//One instrument on one account. Also there when it was sold during the period, because it still earned something.
@Getter
@Setter
public class PortfolioHoldingResponseDTO {

    private String instrumentId;
    private String name;
    @Nullable private String ticker;
    private String quantity;        //0 when everything was sold
    private PerformanceResponseDTO performance;

    //At the end of the period, in the currency the instrument trades in
    @Nullable private String price;
    @Nullable private String priceCurrency;
    @Nullable private String priceDate;
    //MARKET, or TRADE when the newest known price is from your own last trade
    @Schema(implementation = InstrumentPrice.Source.class)
    @Nullable private String priceSource;

    //The price of one share in PLN on evenly spread days, for a small chart
    private List<String> trend;
}

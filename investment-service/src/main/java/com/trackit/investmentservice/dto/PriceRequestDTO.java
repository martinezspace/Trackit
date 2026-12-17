package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//An instrument that needs prices. Internal, for price-worker.
@Getter
@Setter
public class PriceRequestDTO {

    private String instrumentId;
    @Nullable private String ticker;
    @Nullable private String isin;
    @Nullable private String currency;

    //What the provider calls it, and what its prices are in. Null when it wasn't asked yet.
    @Nullable private String symbol;
    @Nullable private String symbolCurrency;

    private String from;
}

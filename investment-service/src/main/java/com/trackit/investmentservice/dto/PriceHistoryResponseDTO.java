package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PriceHistoryResponseDTO {

    private String id;
    private String instrumentId;
    @Nullable private String instrumentTicker;
    private String instrumentName;
    private String priceDate;
    private String closePrice;
    private String currency;
    @Nullable private String source;
    private String createdAt;
}

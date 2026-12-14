package com.trackit.investmentservice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StockSplitResponseDTO {

    private String id;
    private String instrumentId;
    private String splitDate;
    private String sharesBefore;
    private String sharesAfter;
}

package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.InstrumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InstrumentResponseDTO {

    private String id;
    @Nullable private String isin;
    @Nullable private String ticker;
    private String name;
    @Schema(implementation = InstrumentType.class)
    private String instrumentType;
    @Nullable private String currency;
    @Nullable private String exchange;
    @Nullable private String country;
    private String createdAt;
}

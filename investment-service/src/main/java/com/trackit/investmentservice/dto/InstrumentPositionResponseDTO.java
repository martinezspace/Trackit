package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.InstrumentPrice;
import com.trackit.investmentservice.model.InstrumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

//Everything about one instrument on the chosen accounts. Amounts are in the main currency, prices in what the instrument trades in.
@Getter
@Setter
public class InstrumentPositionResponseDTO {

    private String instrumentId;
    private String name;
    @Nullable private String ticker;
    @Schema(implementation = InstrumentType.class)
    private String type;
    private boolean confirmed;          //False while the type is only a guess
    private boolean importing;          //Amounts are unknown until the import is done

    //All open accounts that hold it now, also those that weren't chosen
    private List<String> heldByAccountIds;

    //At the end of the period
    @Nullable private String price;
    @Nullable private String priceCurrency;
    @Nullable private String priceDate;
    //MARKET, or TRADE when the newest known price is from your own last trade
    @Schema(implementation = InstrumentPrice.Source.class)
    @Nullable private String priceSource;
    @Nullable private String priceChangePct;

    //One entry per day of the period, starting with the first known price
    private List<InstrumentDayResponseDTO> days;

    //What it earned during the period, the same as in the portfolio
    private PerformanceResponseDTO performance;

    //Both cover everything until today, whatever the period is. The newest transaction comes first.
    private PositionResponseDTO position;
    private List<InstrumentTransactionResponseDTO> transactions;

    //Only for treasury bonds
    @Nullable private BondDetailsResponseDTO bond;
}

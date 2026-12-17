package com.trackit.investmentservice.mapper;

import com.trackit.investmentservice.dto.PriceHistoryResponseDTO;
import com.trackit.investmentservice.model.Listing;
import com.trackit.investmentservice.model.PriceHistory;
import org.springframework.stereotype.Component;

@Component
public class PriceHistoryMapper {

    //Entity => ResponseDTO
    public PriceHistoryResponseDTO toResponseDTO(PriceHistory priceHistory) {
        Listing listing = priceHistory.getListing();
        PriceHistoryResponseDTO response = new PriceHistoryResponseDTO();
        response.setId(priceHistory.getId().toString());
        response.setInstrumentId(listing.getInstrument().getId().toString());
        response.setInstrumentTicker(listing.getTicker());
        response.setInstrumentName(listing.getInstrument().getName());
        response.setPriceDate(priceHistory.getPriceDate().toString());
        response.setClosePrice(priceHistory.getClosePrice().toPlainString());
        response.setCurrency(priceHistory.getCurrency());
        response.setSource(priceHistory.getSource());
        response.setCreatedAt(priceHistory.getCreatedAt() != null
                ? priceHistory.getCreatedAt().toString()
                : null);
        return response;
    }
}

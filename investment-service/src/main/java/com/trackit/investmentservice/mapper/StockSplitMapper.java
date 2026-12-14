package com.trackit.investmentservice.mapper;

import com.trackit.investmentservice.dto.StockSplitResponseDTO;
import com.trackit.investmentservice.model.StockSplit;
import org.springframework.stereotype.Component;

@Component
public class StockSplitMapper {

    public StockSplitResponseDTO toResponseDTO(StockSplit split) {
        StockSplitResponseDTO response = new StockSplitResponseDTO();
        response.setId(split.getId().toString());
        response.setInstrumentId(split.getInstrument().getId().toString());
        response.setSplitDate(split.getSplitDate().toString());
        response.setSharesBefore(split.getSharesBefore().stripTrailingZeros().toPlainString());
        response.setSharesAfter(split.getSharesAfter().stripTrailingZeros().toPlainString());
        return response;
    }
}

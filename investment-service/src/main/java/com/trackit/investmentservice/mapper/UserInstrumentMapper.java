package com.trackit.investmentservice.mapper;

import com.trackit.investmentservice.dto.UserInstrumentResponseDTO;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentDetails;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class UserInstrumentMapper {

    public UserInstrumentResponseDTO toResponseDTO(Instrument instrument, InstrumentDetails details, boolean onOki,
                                                   List<Instrument> possibleDuplicates, List<Instrument> keptSeparate,
                                                   List<Instrument> merged) {
        UserInstrumentResponseDTO response = new UserInstrumentResponseDTO();
        response.setId(instrument.getId().toString());
        response.setName(instrument.getName());
        response.setTicker(instrument.getTicker());
        response.setIsin(instrument.getIsin());
        response.setType(details.type().name());
        response.setCountry(details.country());
        response.setConfirmed(details.confirmed());
        response.setOnOki(onOki);
        response.setOkiTaxFree(details.okiTaxFree());
        response.setPossibleDuplicates(possibleDuplicates.stream().map(this::toRelatedDTO).toList());
        response.setKeptSeparate(keptSeparate.stream().map(this::toRelatedDTO).toList());
        response.setMerged(merged.stream().map(this::toRelatedDTO).toList());
        return response;
    }

    private UserInstrumentResponseDTO.RelatedDTO toRelatedDTO(Instrument instrument) {
        UserInstrumentResponseDTO.RelatedDTO response = new UserInstrumentResponseDTO.RelatedDTO();
        response.setId(instrument.getId().toString());
        response.setName(instrument.getName());
        response.setTicker(instrument.getTicker());
        response.setIsin(instrument.getIsin());
        return response;
    }
}

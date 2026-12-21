package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.InstrumentCreateDTO;
import com.trackit.investmentservice.dto.InstrumentResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.mapper.InstrumentMapper;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.prices.LogoAddress;
import com.trackit.investmentservice.prices.PriceUpdateRepository;
import com.trackit.investmentservice.repository.InstrumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InstrumentService {

    private final InstrumentRepository instrumentRepository;
    private final InstrumentMapper instrumentMapper;
    private final PriceUpdateRepository priceUpdateRepository;

    //Queries
    public InstrumentResponseDTO getById(UUID id) {
        Instrument instrument = instrumentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Instrument Not Found: " + id));
        return instrumentMapper.toResponseDTO(instrument);
    }

    //Where any instrument's logo is, also one the user doesn't own, as on someone else's post
    public Optional<String> logoOf(UUID id) {
        return instrumentRepository.findById(id).flatMap(instrument -> LogoAddress.of(instrument.getIsin(),
                priceUpdateRepository.findSymbols(List.of(id)).get(id)));
    }

    public InstrumentResponseDTO getByIsin(String isin) {
        Instrument instrument = instrumentRepository.findByIsin(isin)
                .orElseThrow(() -> new ResourceNotFoundException("Instrument Not Found for ISIN: " + isin));
        return instrumentMapper.toResponseDTO(instrument);
    }

    public List<InstrumentResponseDTO> getByType(InstrumentType type) {
        return instrumentRepository.findByInstrumentType(type)
                .stream()
                .map(instrumentMapper::toResponseDTO)
                .collect(Collectors.toList());
    }

    //Commands
    public InstrumentResponseDTO createInstrument(InstrumentCreateDTO request) {
        //If ISIN provided - check for duplicates
        if (request.getIsin() != null && !request.getIsin().isEmpty()) {
            if (instrumentRepository.existsByIsin(request.getIsin())) {
                throw new IllegalArgumentException(
                        "Instrument already exists with ISIN: " + request.getIsin());
            }
        }
        //If no ISIN - check for duplicate name (PPK funds)
        if (request.getIsin() == null || request.getIsin().isEmpty()) {
            if (instrumentRepository.existsByName(request.getName())) {
                throw new IllegalArgumentException(
                        "Instrument already exists with name: " + request.getName());
            }
        }

        Instrument instrument = instrumentMapper.toEntity(request);
        return instrumentMapper.toResponseDTO(instrumentRepository.save(instrument));
    }
}

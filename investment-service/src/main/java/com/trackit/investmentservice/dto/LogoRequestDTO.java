package com.trackit.investmentservice.dto;

//An instrument whose logo is missing or old. Internal, for price-worker.
public record LogoRequestDTO(String instrumentId, String symbol) {}

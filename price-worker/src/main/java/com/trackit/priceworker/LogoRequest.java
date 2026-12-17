package com.trackit.priceworker;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** An instrument whose logo investment-service needs. The symbol is the provider's. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LogoRequest(String instrumentId, String symbol) {}

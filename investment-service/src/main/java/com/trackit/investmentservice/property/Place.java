package com.trackit.investmentservice.property;

import java.math.BigDecimal;

//An address and where it is, in metres of the grid Polish registers use (EPSG:2180)
public record Place(String address, BigDecimal north, BigDecimal east) {}

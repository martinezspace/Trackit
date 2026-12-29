package com.trackit.investmentservice.property;

import java.math.BigDecimal;
import java.time.LocalDate;

//low and high: about 7 in 10 flats like it are sold between them
//distance: the furthest sale it's based on, in metres
public record Estimate(BigDecimal value, BigDecimal low, BigDecimal high, int sales, int distance, LocalDate newestSale) {}

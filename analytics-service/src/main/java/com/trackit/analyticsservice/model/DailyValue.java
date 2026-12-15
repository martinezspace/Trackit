package com.trackit.analyticsservice.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// What an account was worth at the end of a day, in its own currency. A null value is unknown, not 0.
public record DailyValue(UUID accountId, LocalDate date, BigDecimal value) {}

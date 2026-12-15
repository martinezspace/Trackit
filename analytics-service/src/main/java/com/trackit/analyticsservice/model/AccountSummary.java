package com.trackit.analyticsservice.model;

import java.math.BigDecimal;
import java.time.LocalDate;

// An account with the range of its daily values. All three are null when there are none yet.
public record AccountSummary(Account account, LocalDate firstDate, LocalDate lastDate, BigDecimal latestValue) {}

package com.trackit.analyticsservice.model;

import java.util.UUID;

// A copy of an account from investment-service or bank-account-service
public record Account(UUID id, UUID userId, AccountSource source, String type, String name, String currency,
                      boolean closed) {}

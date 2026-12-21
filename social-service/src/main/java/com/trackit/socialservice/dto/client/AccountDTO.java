package com.trackit.socialservice.dto.client;

import java.util.UUID;

/**
 * What social-service reads of investment-service's /api/investment-accounts: only what names an account to
 * followers without its own name, which is private. Mirrors InvestmentAccountResponseDTO by hand.
 */
public record AccountDTO(UUID id, String accountType, String brokerName, boolean active) {
}

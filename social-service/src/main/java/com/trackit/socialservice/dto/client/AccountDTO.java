package com.trackit.socialservice.dto.client;

import java.util.UUID;

/**
 * What social-service reads of investment-service's /api/investment-accounts. The owner's own name for an account is
 * private: only a partner they share it with sees it, and followers see its kind and broker. Mirrors
 * InvestmentAccountResponseDTO by hand.
 */
public record AccountDTO(UUID id, String accountType, String brokerName, boolean active, String displayName) {
}

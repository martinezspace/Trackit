package com.trackit.socialservice.dto.client;

import java.util.UUID;

/**
 * What social-service reads of bank-account-service's /api/bank-accounts. The number only tells whether two partners
 * have the same account, and never leaves this service. Mirrors BankAccountResponseDTO by hand.
 */
public record BankAccountDTO(UUID id, String displayName, String name, String iban, String accountType,
                             boolean active) {
}

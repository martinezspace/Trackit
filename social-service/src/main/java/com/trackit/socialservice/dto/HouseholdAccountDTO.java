package com.trackit.socialservice.dto;

import com.trackit.socialservice.model.HouseholdLevel;

import java.util.UUID;

//An account shared with the partner, and how much of it. HOLDINGS is for investment accounts, the others for bank ones.
public record HouseholdAccountDTO(UUID accountId, HouseholdLevel level) {
}

package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

/**
 * Who the user shares a household with and since which day, whom they invited, and who invited them, the newest
 * first. Partner and since are there together. Sharing is what the user themselves chose to share with the partner,
 * or with the one they invited. What the other person chose isn't told, only shown.
 */
public record HouseholdResponseDTO(@Nullable PersonResponseDTO partner, @Nullable String since,
                                   @Nullable PersonResponseDTO invited, List<PersonResponseDTO> invitations,
                                   HouseholdSharingDTO sharing) {
}

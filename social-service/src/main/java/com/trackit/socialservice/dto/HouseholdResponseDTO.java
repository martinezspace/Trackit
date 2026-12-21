package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

/**
 * Who the user shares a household with and since which day, whom they invited, and who invited them, the newest
 * first. Partner and since are there together.
 */
public record HouseholdResponseDTO(@Nullable PersonResponseDTO partner, @Nullable String since,
                                   @Nullable PersonResponseDTO invited, List<PersonResponseDTO> invitations) {
}

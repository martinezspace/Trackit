package com.trackit.socialservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

/**
 * Someone else, as the user sees them: who they are and how the two are connected. Two people who follow each other
 * are friends.
 */
public record PersonResponseDTO(String userId, String handle, String displayName, @Nullable String bio,
                                String createdAt,
                                @Schema(implementation = FollowState.class) String following,
                                boolean followsYou,
                                //They asked to follow the user, who hasn't answered
                                boolean requestedYou,
                                @Schema(implementation = PartnerState.class) String partner) {
}

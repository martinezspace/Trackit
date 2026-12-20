package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

//The user's own profile, with what followers see of them
public record ProfileResponseDTO(String userId, String handle, String displayName, @Nullable String bio,
                                 String createdAt, SharingResponseDTO sharing) {
}

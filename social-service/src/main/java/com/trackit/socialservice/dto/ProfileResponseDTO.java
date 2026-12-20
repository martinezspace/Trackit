package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

//The user's own profile, with what followers see of them, how many follow and are followed, and requests to answer
public record ProfileResponseDTO(String userId, String handle, String displayName, @Nullable String bio,
                                 String createdAt, SharingResponseDTO sharing,
                                 long followers, long following, long requests) {
}

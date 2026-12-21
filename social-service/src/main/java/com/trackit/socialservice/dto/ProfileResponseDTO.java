package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

//The user's own profile, with what followers see of them, how many follow and are followed, and requests to answer
public record ProfileResponseDTO(String userId, String handle, String displayName, @Nullable String bio,
                                 String createdAt, SharingResponseDTO sharing,
                                 //The investment accounts followers see, in the order they were shared
                                 List<SharedAccountResponseDTO> accounts,
                                 long followers, long following, long requests) {
}

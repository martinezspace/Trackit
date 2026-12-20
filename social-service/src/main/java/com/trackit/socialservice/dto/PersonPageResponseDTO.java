package com.trackit.socialservice.dto;

//Someone's page: who they are, how the user is connected to them, and how many people they follow and are followed by
public record PersonPageResponseDTO(PersonResponseDTO person, long followers, long following) {
}

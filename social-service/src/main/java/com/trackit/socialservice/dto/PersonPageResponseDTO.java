package com.trackit.socialservice.dto;

//Someone's page: who they are, how the user is connected to them, and how many people they follow and are followed by.
//sharesWithYou is whether the user sees their numbers and posts: a follower they accepted, or a partner they let.
public record PersonPageResponseDTO(PersonResponseDTO person, long followers, long following, boolean sharesWithYou) {
}

package com.trackit.socialservice.dto;

import java.util.List;

//Someone followed by people the user follows: the first two of them by name, and how many there are
public record SuggestionResponseDTO(PersonResponseDTO person, List<String> followedBy, long followedByCount) {
}

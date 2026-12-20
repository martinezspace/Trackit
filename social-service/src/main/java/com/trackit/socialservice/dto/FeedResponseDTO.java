package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

//A page of posts, the newest first. older is what to send as before for the next page, null when there's none.
public record FeedResponseDTO(List<PostResponseDTO> posts, @Nullable String older) {
}

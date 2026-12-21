package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

//A comment as its reader sees it. canDelete: their own, or any on their own post. Times are instants.
public record CommentResponseDTO(String id, AuthorResponseDTO author, boolean mine, boolean canDelete, String body,
                                 String writtenAt, @Nullable String editedAt) {
}

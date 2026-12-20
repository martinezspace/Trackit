package com.trackit.socialservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

/**
 * A post as its readers see it. Times are instants (ISO-8601 with Z). The split is empty unless the author shares
 * their portfolio in posts.
 */
public record PostResponseDTO(String id, AuthorResponseDTO author, boolean mine,
                              String side, @Schema(implementation = PostLabel.class) String label,
                              String tradedOn, String instrumentName, @Nullable String ticker,
                              @Nullable String percentBefore, @Nullable String percentAfter,
                              String body, String publishedAt, @Nullable String editedAt,
                              List<PostShareResponseDTO> split) {
}

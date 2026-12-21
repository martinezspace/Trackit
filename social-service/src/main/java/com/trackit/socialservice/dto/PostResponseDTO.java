package com.trackit.socialservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

/**
 * A post as its readers see it, with how many comments they see. Times are instants (ISO-8601 with Z). The percentages
 * are of the account it names: its public name, or its kind and broker without one. Posts from before accounts were
 * shared one by one name none, and their percentages are of everything. The split is empty unless the author shares
 * their portfolio in posts.
 */
public record PostResponseDTO(String id, AuthorResponseDTO author, boolean mine,
                              String side, @Schema(implementation = PostLabel.class) String label,
                              String tradedOn, String instrumentId, String instrumentName, @Nullable String ticker,
                              @Nullable String accountType, @Nullable String broker, @Nullable String accountName,
                              @Nullable String percentBefore, @Nullable String percentAfter,
                              String body, String publishedAt, @Nullable String editedAt, long comments,
                              List<PostShareResponseDTO> split) {
}

package com.trackit.socialservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

//Something someone did that the user should know about. comment is there only for a comment. at is an instant.
public record NotificationResponseDTO(String id, @Schema(implementation = NotificationType.class) String type,
                                      String at, PersonResponseDTO person,
                                      @Nullable NotificationCommentResponseDTO comment) {
}

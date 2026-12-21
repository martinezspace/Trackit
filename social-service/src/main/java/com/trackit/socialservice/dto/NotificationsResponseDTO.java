package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

/**
 * A page of notifications, the newest first. Those later than seenUntil are new, and all of them are when it's null.
 * older is what to send as before for the next page, null when there's none.
 */
public record NotificationsResponseDTO(List<NotificationResponseDTO> notifications, @Nullable String seenUntil,
                                       @Nullable String older) {
}

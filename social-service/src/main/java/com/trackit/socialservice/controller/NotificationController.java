package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.NewNotificationsResponseDTO;
import com.trackit.socialservice.dto.NotificationsResponseDTO;
import com.trackit.socialservice.dto.SeenRequestDTO;
import com.trackit.socialservice.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Follow requests, partner invitations, their answers and comments the user should know about")
public class NotificationController {

    private final NotificationService notifications;

    @GetMapping
    @Operation(summary = "The newest first, 20 at a time. None without a profile.")
    public NotificationsResponseDTO notifications(@RequestHeader("X-User-Id") UUID userId,
                                                  @RequestParam(required = false) String before) {
        return notifications.notifications(userId, before);
    }

    @GetMapping("/new")
    @Operation(summary = "How many the user hasn't seen yet")
    public NewNotificationsResponseDTO countNew(@RequestHeader("X-User-Id") UUID userId) {
        return new NewNotificationsResponseDTO(notifications.countNew(userId));
    }

    @PutMapping("/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark everything up to a moment as seen")
    public void markSeen(@RequestHeader("X-User-Id") UUID userId, @RequestBody SeenRequestDTO request) {
        notifications.markSeen(userId, request.until());
    }
}

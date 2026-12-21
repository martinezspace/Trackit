package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.ProfileResponseDTO;
import com.trackit.socialservice.dto.ProfileUpdateDTO;
import com.trackit.socialservice.dto.SharedAccountUpdateDTO;
import com.trackit.socialservice.dto.SharingUpdateDTO;
import com.trackit.socialservice.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
@Tag(name = "Profile", description = "The user's own profile and what followers see")
public class ProfileController {

    private final ProfileService service;

    @GetMapping
    @Operation(summary = "The user's profile, 404 when they haven't made one yet")
    public ProfileResponseDTO get(@RequestHeader("X-User-Id") UUID userId) {
        return service.get(userId);
    }

    @PutMapping
    @Operation(summary = "Make or change the profile. A handle that's taken or malformed answers 400 with the reason.")
    public ProfileResponseDTO save(@RequestHeader("X-User-Id") UUID userId, @RequestBody ProfileUpdateDTO request) {
        return service.save(userId, request);
    }

    @PutMapping("/accounts/{accountId}")
    @Operation(summary = "Share an investment account with followers, or rename one that's shared",
            description = "Only an open account of the user's own, else 404. Without a public name followers see "
                    + "its kind and broker.")
    public ProfileResponseDTO shareAccount(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID accountId,
                                           @RequestBody SharedAccountUpdateDTO request) {
        return service.shareAccount(userId, accountId, request.publicName());
    }

    @DeleteMapping("/accounts/{accountId}")
    @Operation(summary = "Stop sharing an investment account", description = "Posts already written about it stay.")
    public ProfileResponseDTO stopSharingAccount(@RequestHeader("X-User-Id") UUID userId,
                                                 @PathVariable UUID accountId) {
        return service.stopSharingAccount(userId, accountId);
    }

    @PatchMapping("/sharing")
    @Operation(summary = "Change what followers see. Only the switches given change.")
    public ProfileResponseDTO updateSharing(@RequestHeader("X-User-Id") UUID userId,
                                            @RequestBody SharingUpdateDTO request) {
        return service.updateSharing(userId, request);
    }
}

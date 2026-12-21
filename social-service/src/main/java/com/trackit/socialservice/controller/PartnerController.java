package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.HouseholdResponseDTO;
import com.trackit.socialservice.dto.HouseholdSharingDTO;
import com.trackit.socialservice.service.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Household", description = "Inviting a partner, answering and ending. One partner at a time.")
public class PartnerController {

    private final PartnerService partners;

    @GetMapping("/household")
    @Operation(summary = "The user's partner, whom they invited, and who invited them")
    public HouseholdResponseDTO household(@RequestHeader("X-User-Id") UUID userId) {
        return partners.household(userId);
    }

    @DeleteMapping("/household")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "End sharing a household, for both people at once")
    public void end(@RequestHeader("X-User-Id") UUID userId) {
        partners.end(userId);
    }

    @PostMapping("/partner-invitations/{otherId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Invite someone to share a household. They have to accept.",
            description = "400 when the user has a partner or another invitation waiting, or when this person already "
                    + "invited them. What to share is seen only once they accept. Without it, nothing is.")
    public void invite(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID otherId,
                       @RequestBody(required = false) HouseholdSharingDTO sharing) {
        partners.invite(userId, otherId, sharing);
    }

    @DeleteMapping("/partner-invitations/{otherId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Withdraw the invitation to someone, or decline theirs")
    public void removeInvitation(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID otherId) {
        partners.removeInvitation(userId, otherId);
    }

    @PostMapping("/partner-invitations/{inviterId}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Share a household with someone who invited the user. 404 when they withdrew it.")
    public void accept(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID inviterId,
                       @RequestBody(required = false) HouseholdSharingDTO sharing) {
        partners.accept(userId, inviterId, sharing);
    }

    @PutMapping("/household/{otherId}/sharing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Choose what the partner sees, all at once",
            description = "For the partner, or someone the user invited, else 404. An account that isn't listed isn't "
                    + "shared. Only the user's own open accounts can be.")
    public void share(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID otherId,
                      @RequestBody HouseholdSharingDTO sharing) {
        partners.share(userId, otherId, sharing);
    }
}

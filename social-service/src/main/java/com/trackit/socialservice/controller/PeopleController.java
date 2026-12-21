package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.PersonNumbersResponseDTO;
import com.trackit.socialservice.dto.PersonPageResponseDTO;
import com.trackit.socialservice.dto.PersonResponseDTO;
import com.trackit.socialservice.dto.SuggestionResponseDTO;
import com.trackit.socialservice.service.FollowService;
import com.trackit.socialservice.service.NumbersService;
import com.trackit.socialservice.service.PeopleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "People", description = "Finding people, following them, answering requests and blocking")
public class PeopleController {

    private final PeopleService people;
    private final FollowService follows;
    private final NumbersService numbers;

    @GetMapping("/people")
    @Operation(summary = "People whose handle starts with the text or whose name contains it, at most 20. Shorter than 2 letters finds nobody.")
    public List<PersonResponseDTO> search(@RequestHeader("X-User-Id") UUID userId,
                                          @RequestParam(defaultValue = "") String query) {
        return people.search(userId, query);
    }

    @GetMapping("/people/suggestions")
    @Operation(summary = "People followed by those the user follows, the most connected first, at most 5")
    public List<SuggestionResponseDTO> suggestions(@RequestHeader("X-User-Id") UUID userId) {
        return people.suggestions(userId);
    }

    @GetMapping("/people/{handle}")
    @Operation(summary = "Someone's page. 404 when nobody has the handle, or either one blocked the other.")
    public PersonPageResponseDTO page(@RequestHeader("X-User-Id") UUID userId, @PathVariable String handle) {
        return people.page(userId, handle);
    }

    @GetMapping("/people/{handle}/numbers")
    @Operation(summary = "What someone shares for a period, for them, the followers they accepted and their partner",
            description = "Worked out as their own Profile works it out. Anything not shared is null. 404 for anyone "
                    + "else, or when either one blocked the other.")
    public PersonNumbersResponseDTO numbers(
            @RequestHeader("X-User-Id") UUID userId, @PathVariable String handle,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "PLN, EUR or USD, the viewer's main currency. PLN without it.")
            @RequestParam(required = false) String currency) {
        return numbers.numbers(userId, handle, from, to, currency);
    }

    @GetMapping("/followers")
    @Operation(summary = "The user's followers, by name")
    public List<PersonResponseDTO> followers(@RequestHeader("X-User-Id") UUID userId) {
        return people.followers(userId);
    }

    @GetMapping("/following")
    @Operation(summary = "Everyone the user follows or asked to follow, by name")
    public List<PersonResponseDTO> following(@RequestHeader("X-User-Id") UUID userId) {
        return people.following(userId);
    }

    @GetMapping("/follow-requests")
    @Operation(summary = "Requests to follow the user that wait for an answer, the newest first")
    public List<PersonResponseDTO> requests(@RequestHeader("X-User-Id") UUID userId) {
        return people.requests(userId);
    }

    @GetMapping("/blocks")
    @Operation(summary = "The people the user blocked, the latest first")
    public List<PersonResponseDTO> blocked(@RequestHeader("X-User-Id") UUID userId) {
        return people.blocked(userId);
    }

    @PostMapping("/follows/{otherId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Ask to follow someone. They have to accept.")
    public void follow(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID otherId) {
        follows.follow(userId, otherId);
    }

    @DeleteMapping("/follows/{otherId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Unfollow someone, or withdraw a request")
    public void unfollow(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID otherId) {
        follows.unfollow(userId, otherId);
    }

    @PostMapping("/follow-requests/{followerId}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Let someone follow the user. 404 when the request was withdrawn.")
    public void accept(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID followerId) {
        follows.accept(userId, followerId);
    }

    @DeleteMapping("/follow-requests/{followerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Decline a request to follow the user")
    public void decline(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID followerId) {
        follows.decline(userId, followerId);
    }

    @DeleteMapping("/followers/{followerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Stop someone following the user")
    public void removeFollower(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID followerId) {
        follows.removeFollower(userId, followerId);
    }

    @PutMapping("/blocks/{otherId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Block someone: ends follows both ways and hides each from the other")
    public void block(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID otherId) {
        follows.block(userId, otherId);
    }

    @DeleteMapping("/blocks/{otherId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Unblock someone")
    public void unblock(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID otherId) {
        follows.unblock(userId, otherId);
    }
}

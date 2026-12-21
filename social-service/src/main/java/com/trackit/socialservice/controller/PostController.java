package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.DismissRequestDTO;
import com.trackit.socialservice.dto.FeedResponseDTO;
import com.trackit.socialservice.dto.OfferedTradeResponseDTO;
import com.trackit.socialservice.dto.PostEditDTO;
import com.trackit.socialservice.dto.PostRequestDTO;
import com.trackit.socialservice.dto.PostResponseDTO;
import com.trackit.socialservice.service.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Posts", description = "Posts about trades, the feed, and trades waiting for a post")
public class PostController {

    private final PostService posts;

    @GetMapping("/offered-trades")
    @Operation(summary = "Trades of the last 14 days without a post, the newest first. None without a profile.")
    public List<OfferedTradeResponseDTO> offered(@RequestHeader("X-User-Id") UUID userId) {
        return posts.offered(userId);
    }

    @PostMapping("/offered-trades/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Stop offering trades")
    public void dismiss(@RequestHeader("X-User-Id") UUID userId, @RequestBody DismissRequestDTO request) {
        posts.dismiss(userId, request.tradeIds());
    }

    @PostMapping("/posts")
    @Operation(summary = "Write about an offered trade. What it did to the portfolio is read again from investment-service.")
    public PostResponseDTO publish(@RequestHeader("X-User-Id") UUID userId, @RequestBody PostRequestDTO request) {
        return posts.publish(userId, request.tradeId(), request.body());
    }

    @GetMapping("/posts/{id}")
    @Operation(summary = "One post, for its author, their followers and partner")
    public PostResponseDTO post(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID id) {
        return posts.post(userId, id);
    }

    @PatchMapping("/posts/{id}")
    @Operation(summary = "Change the text of the user's own post, which then shows as edited")
    public PostResponseDTO edit(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID id,
                                @RequestBody PostEditDTO request) {
        return posts.edit(userId, id, request.body());
    }

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete the user's own post")
    public void delete(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID id) {
        posts.delete(userId, id);
    }

    @GetMapping("/feed")
    @Operation(summary = "Posts of the user, everyone they follow and their partner, the newest first, 20 at a time")
    public FeedResponseDTO feed(@RequestHeader("X-User-Id") UUID userId,
                                @Parameter(description = "The older of the page before, for the next page")
                                @RequestParam(required = false) String before) {
        return posts.feed(userId, before);
    }

    @GetMapping("/people/{handle}/posts")
    @Operation(summary = "Someone's posts, for them, their followers and partner, 20 at a time")
    public FeedResponseDTO postsOf(@RequestHeader("X-User-Id") UUID userId, @PathVariable String handle,
                                   @RequestParam(required = false) String before) {
        return posts.postsOf(userId, handle, before);
    }
}

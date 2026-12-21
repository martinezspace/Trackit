package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.CommentRequestDTO;
import com.trackit.socialservice.dto.CommentResponseDTO;
import com.trackit.socialservice.service.CommentService;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Comments", description = "Comments on posts, for whoever sees the post")
public class CommentController {

    private final CommentService comments;

    @GetMapping("/posts/{id}/comments")
    @Operation(summary = "A post's comments, the oldest first")
    public List<CommentResponseDTO> commentsOn(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID id) {
        return comments.commentsOn(userId, id);
    }

    @PostMapping("/posts/{id}/comments")
    @Operation(summary = "Comment on a post the user sees")
    public CommentResponseDTO write(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID id,
                                    @RequestBody CommentRequestDTO request) {
        return comments.write(userId, id, request.body());
    }

    @PatchMapping("/comments/{id}")
    @Operation(summary = "Change the user's own comment, which then shows as edited")
    public CommentResponseDTO edit(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID id,
                                   @RequestBody CommentRequestDTO request) {
        return comments.edit(userId, id, request.body());
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete the user's own comment, or any on their own post")
    public void delete(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID id) {
        comments.delete(userId, id);
    }
}

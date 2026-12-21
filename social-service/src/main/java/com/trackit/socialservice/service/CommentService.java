package com.trackit.socialservice.service;

import com.trackit.socialservice.dto.AuthorResponseDTO;
import com.trackit.socialservice.dto.CommentResponseDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Comment;
import com.trackit.socialservice.model.Post;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.CommentRepository;
import com.trackit.socialservice.repository.PostRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Comments on posts. Whoever sees a post sees its comments and can write one. Only the author changes a comment, and
 * the author or the post's author deletes it.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CommentService {

    static final int LONGEST = 2000;
    static final String NOT_FOUND = "That comment can't be found";

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final ProfileRepository profileRepository;
    private final PostService postService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<CommentResponseDTO> commentsOn(UUID viewerId, UUID postId) {
        Post post = visiblePost(viewerId, postId);
        List<Comment> comments = commentRepository.visibleOn(postId, viewerId);
        Map<UUID, Profile> authors = profileRepository.findAllById(comments.stream().map(Comment::getAuthorId)
                .collect(Collectors.toSet())).stream().collect(Collectors.toMap(Profile::getUserId, Function.identity()));
        return comments.stream().map(comment -> toResponse(comment, authors.get(comment.getAuthorId()), post, viewerId))
                .toList();
    }

    public CommentResponseDTO write(UUID viewerId, UUID postId, String text) {
        Profile author = profileRepository.findById(viewerId)
                .orElseThrow(() -> new IllegalStateException(FollowService.NO_PROFILE));
        Post post = visiblePost(viewerId, postId);
        Comment comment = new Comment();
        comment.setId(UUID.randomUUID());
        comment.setPostId(postId);
        comment.setAuthorId(viewerId);
        comment.setBody(bodyOf(text));
        comment.setWrittenAt(LocalDateTime.now(clock));
        return toResponse(commentRepository.save(comment), author, post, viewerId);
    }

    public CommentResponseDTO edit(UUID viewerId, UUID commentId, String text) {
        Comment comment = commentRepository.findByIdAndAuthorId(commentId, viewerId)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
        Post post = visiblePost(viewerId, comment.getPostId());
        String body = bodyOf(text);
        if (!body.equals(comment.getBody())) {
            comment.setBody(body);
            comment.setEditedAt(LocalDateTime.now(clock));
        }
        return toResponse(comment, profileRepository.findById(viewerId).orElseThrow(), post, viewerId);
    }

    //Deleting one that's already gone does nothing. Someone else's on someone else's post is missing.
    public void delete(UUID viewerId, UUID commentId) {
        commentRepository.findById(commentId).ifPresent(comment -> {
            boolean onOwnPost = postRepository.findById(comment.getPostId())
                    .map(post -> post.getAuthorId().equals(viewerId)).orElse(false);
            if (!comment.getAuthorId().equals(viewerId) && !onOwnPost) {
                throw new ResourceNotFoundException(NOT_FOUND);
            }
            commentRepository.delete(comment);
        });
    }

    private Post visiblePost(UUID viewerId, UUID postId) {
        return postRepository.findById(postId).filter(post -> postService.canSee(viewerId, post.getAuthorId()))
                .orElseThrow(() -> new ResourceNotFoundException(PostService.NOT_FOUND));
    }

    private CommentResponseDTO toResponse(Comment comment, Profile author, Post post, UUID viewerId) {
        boolean mine = comment.getAuthorId().equals(viewerId);
        return new CommentResponseDTO(comment.getId().toString(),
                new AuthorResponseDTO(author.getUserId().toString(), author.getHandle(), author.getDisplayName()),
                mine, mine || post.getAuthorId().equals(viewerId), comment.getBody(), instant(comment.getWrittenAt()),
                comment.getEditedAt() == null ? null : instant(comment.getEditedAt()));
    }

    private static String bodyOf(String text) {
        String body = text == null ? "" : text.strip();
        if (body.isEmpty()) throw new IllegalArgumentException("A comment needs a few words");
        if (body.length() > LONGEST) throw new IllegalArgumentException("A comment can be at most 2,000 characters");
        return body;
    }

    private String instant(LocalDateTime time) {
        return time.atZone(clock.getZone()).toInstant().toString();
    }
}

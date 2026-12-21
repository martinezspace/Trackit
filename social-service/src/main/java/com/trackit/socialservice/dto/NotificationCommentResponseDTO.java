package com.trackit.socialservice.dto;

//The comment a notification is about, and the post it's on
public record NotificationCommentResponseDTO(String id, String body, String postId, String instrumentName,
                                             boolean onOwnPost) {
}

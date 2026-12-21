package com.trackit.socialservice.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "comments")
@Getter
@Setter
@NoArgsConstructor
public class Comment {

    @Id
    private UUID id;

    private UUID postId;
    private UUID authorId;
    private String body;
    private LocalDateTime writtenAt;
    private LocalDateTime editedAt;
}

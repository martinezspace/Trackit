package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.AuthorResponseDTO;
import com.trackit.socialservice.dto.CommentResponseDTO;
import com.trackit.socialservice.exception.GlobalExceptionHandler;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.service.CommentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CommentController.class)
@Import(GlobalExceptionHandler.class)
class CommentControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private CommentService comments;

    private final UUID me = UUID.randomUUID();
    private final UUID postId = UUID.randomUUID();
    private final CommentResponseDTO comment = new CommentResponseDTO(UUID.randomUUID().toString(),
            new AuthorResponseDTO(me.toString(), "adam", "Adam"), true, true, "Good call.", "2026-12-20T10:00:00Z", null);

    @Test
    void commentsOn_listsThem() throws Exception {
        when(comments.commentsOn(me, postId)).thenReturn(List.of(comment));

        mockMvc.perform(get("/api/posts/" + postId + "/comments").header("X-User-Id", me.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].body").value("Good call."))
                .andExpect(jsonPath("$[0].canDelete").value(true));
    }

    @Test
    void write_returnsTheComment_or400WithTheReason() throws Exception {
        when(comments.write(me, postId, "Good call.")).thenReturn(comment);
        when(comments.write(me, postId, "")).thenThrow(new IllegalArgumentException("A comment needs a few words"));

        mockMvc.perform(post("/api/posts/" + postId + "/comments").header("X-User-Id", me.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Good call.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.author.handle").value("adam"));
        mockMvc.perform(post("/api/posts/" + postId + "/comments").header("X-User-Id", me.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A comment needs a few words"));
    }

    @Test
    void delete_returns204_or404WhenItIsntTheirs() throws Exception {
        UUID mine = UUID.randomUUID();
        UUID theirs = UUID.randomUUID();
        doThrow(new ResourceNotFoundException("That comment can't be found")).when(comments).delete(me, theirs);

        mockMvc.perform(delete("/api/comments/" + mine).header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/comments/" + theirs).header("X-User-Id", me.toString()))
                .andExpect(status().isNotFound());
    }
}

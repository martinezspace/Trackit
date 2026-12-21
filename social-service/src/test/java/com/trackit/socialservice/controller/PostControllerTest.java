package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.AuthorResponseDTO;
import com.trackit.socialservice.dto.FeedResponseDTO;
import com.trackit.socialservice.dto.PostResponseDTO;
import com.trackit.socialservice.exception.GlobalExceptionHandler;
import com.trackit.socialservice.service.PostService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PostController.class)
@Import(GlobalExceptionHandler.class)
class PostControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private PostService posts;

    private final UUID me = UUID.randomUUID();
    private final PostResponseDTO post = new PostResponseDTO(UUID.randomUUID().toString(),
            new AuthorResponseDTO(me.toString(), "marcin", "Marcin"), true, "BUY", "NEW", "2026-12-19",
            UUID.randomUUID().toString(), "Novo Nordisk", "NVO", "IKE", "XTB", null, "0.0", "3.0", "Small on purpose.", "2026-12-20T10:00:00Z",
            null, 0, List.of());

    @Test
    void publish_returnsThePost() throws Exception {
        String tradeId = UUID.randomUUID().toString();
        when(posts.publish(me, tradeId, "Small on purpose.")).thenReturn(post);

        mockMvc.perform(post("/api/posts").header("X-User-Id", me.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tradeId\":\"" + tradeId + "\",\"body\":\"Small on purpose.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label").value("NEW"))
                .andExpect(jsonPath("$.author.handle").value("marcin"));
    }

    @Test
    void publish_returns400WithTheReason() throws Exception {
        when(posts.publish(me, "x", "")).thenThrow(new IllegalArgumentException("A post needs a few words"));

        mockMvc.perform(post("/api/posts").header("X-User-Id", me.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tradeId\":\"x\",\"body\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A post needs a few words"));
    }

    @Test
    void feed_passesTheCursor() throws Exception {
        when(posts.feed(me, "2026-12-20T10:00:00Z")).thenReturn(new FeedResponseDTO(List.of(post), null));

        mockMvc.perform(get("/api/feed").param("before", "2026-12-20T10:00:00Z").header("X-User-Id", me.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posts[0].body").value("Small on purpose."));
    }

    @Test
    void dismissAndDelete_return204() throws Exception {
        UUID id = UUID.randomUUID();
        mockMvc.perform(post("/api/offered-trades/dismiss").header("X-User-Id", me.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tradeIds\":[\"a\"]}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/posts/" + id).header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());

        verify(posts).dismiss(me, List.of("a"));
        verify(posts).delete(me, id);
    }
}

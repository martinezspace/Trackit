package com.trackit.socialservice.exception;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GlobalExceptionHandlerTest.Things.class)
@Import({GlobalExceptionHandler.class, GlobalExceptionHandlerTest.Things.class})
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void mistakesInTheRequest_areNotAnsweredAsOurFailure() throws Exception {
        mockMvc.perform(get("/things/not-an-id")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/no-such-address")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/things")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unreadableBody_returns400_withASentenceForTheUser() throws Exception {
        mockMvc.perform(post("/things").contentType(MediaType.APPLICATION_JSON).content("{\"id\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The request can't be read"));
    }

    @Test
    void unexpectedFailure_returns500_withoutItsDetails() throws Exception {
        mockMvc.perform(get("/things/00000000-0000-0000-0000-000000000001"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred"));
    }

    record Thing(UUID id) {}

    @RestController
    static class Things {
        @GetMapping("/things/{id}")
        String one(@PathVariable UUID id) {
            throw new UnsupportedOperationException("secret detail");
        }

        @PostMapping("/things")
        String add(@RequestBody Thing thing) {
            return "added";
        }
    }
}

package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.PersonPageResponseDTO;
import com.trackit.socialservice.dto.PersonResponseDTO;
import com.trackit.socialservice.exception.GlobalExceptionHandler;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.dto.PersonNumbersResponseDTO;
import com.trackit.socialservice.dto.ReturnsResponseDTO;
import com.trackit.socialservice.dto.SharingResponseDTO;
import com.trackit.socialservice.dto.SuggestionResponseDTO;
import com.trackit.socialservice.service.FollowService;
import com.trackit.socialservice.service.NumbersService;
import com.trackit.socialservice.service.PeopleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PeopleController.class)
@Import(GlobalExceptionHandler.class)
class PeopleControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private PeopleService people;
    @MockitoBean private FollowService follows;
    @MockitoBean private NumbersService numbers;

    private final UUID me = UUID.randomUUID();
    private final UUID ola = UUID.randomUUID();
    private final PersonResponseDTO olaSeen = new PersonResponseDTO(ola.toString(), "ola", "Ola", null, "2026-01-10",
            "REQUESTED", false, false, "NONE");

    @Test
    void search_returnsThePeopleFound() throws Exception {
        when(people.search(me, "ol")).thenReturn(List.of(olaSeen));

        mockMvc.perform(get("/api/people").param("query", "ol").header("X-User-Id", me.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].handle").value("ola"))
                .andExpect(jsonPath("$[0].following").value("REQUESTED"));
    }

    @Test
    void suggestions_isNotTakenForAHandle() throws Exception {
        when(people.suggestions(me)).thenReturn(List.of(new SuggestionResponseDTO(
                new PersonResponseDTO(ola.toString(), "ola", "Ola", null, "2026-01-10", "NONE", false, false, "NONE"),
                List.of("Adam"), 1)));

        mockMvc.perform(get("/api/people/suggestions").header("X-User-Id", me.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].person.handle").value("ola"))
                .andExpect(jsonPath("$[0].followedBy[0]").value("Adam"));
    }

    @Test
    void page_returnsCounts() throws Exception {
        when(people.page(me, "ola")).thenReturn(new PersonPageResponseDTO(olaSeen, 3, 5, false));

        mockMvc.perform(get("/api/people/ola").header("X-User-Id", me.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.person.displayName").value("Ola"))
                .andExpect(jsonPath("$.followers").value(3));
    }

    @Test
    void page_returns404_whenHidden() throws Exception {
        when(people.page(me, "ola")).thenThrow(new ResourceNotFoundException("That person can't be found"));

        mockMvc.perform(get("/api/people/ola").header("X-User-Id", me.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("That person can't be found"));
    }

    @Test
    void numbers_passesThePeriodAndCurrency_andLeavesOutWhatIsntShared() throws Exception {
        when(numbers.numbers(me, "ola", LocalDate.of(2026, 1, 1), null, "EUR")).thenReturn(
                new PersonNumbersResponseDTO("EUR", "2026-01-01", "2026-12-20",
                        new SharingResponseDTO(true, false, false, false, false, false),
                        "0.250", null, null, null, ReturnsResponseDTO.NONE, List.of()));

        mockMvc.perform(get("/api/people/ola/numbers").param("from", "2026-01-01").param("currency", "EUR")
                        .header("X-User-Id", me.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.savingsRate").value("0.250"))
                .andExpect(jsonPath("$.netWorth").isEmpty());
    }

    @Test
    void numbers_returns404_toSomeoneWhoDoesntFollow() throws Exception {
        when(numbers.numbers(me, "ola", null, null, null))
                .thenThrow(new ResourceNotFoundException("Only their followers see their numbers"));

        mockMvc.perform(get("/api/people/ola/numbers").header("X-User-Id", me.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Only their followers see their numbers"));
    }

    @Test
    void follow_returns204() throws Exception {
        mockMvc.perform(post("/api/follows/" + ola).header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());

        verify(follows).follow(me, ola);
    }

    @Test
    void follow_returns400WithTheReason_withoutAProfile() throws Exception {
        doThrow(new IllegalStateException("Make your profile first")).when(follows).follow(me, ola);

        mockMvc.perform(post("/api/follows/" + ola).header("X-User-Id", me.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Make your profile first"));
    }

    @Test
    void answeringRemovingAndBlocking_reachTheService() throws Exception {
        mockMvc.perform(post("/api/follow-requests/" + ola + "/accept").header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/follow-requests/" + ola).header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/followers/" + ola).header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/follows/" + ola).header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/api/blocks/" + ola).header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/blocks/" + ola).header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());

        verify(follows).accept(me, ola);
        verify(follows).decline(me, ola);
        verify(follows).removeFollower(me, ola);
        verify(follows).unfollow(me, ola);
        verify(follows).block(me, ola);
        verify(follows).unblock(me, ola);
    }
}

package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.HouseNumberResponseDTO;
import com.trackit.investmentservice.dto.PlaceDTO;
import com.trackit.investmentservice.dto.PropertyResponseDTO;
import com.trackit.investmentservice.dto.StreetResponseDTO;
import com.trackit.investmentservice.dto.TownResponseDTO;
import com.trackit.investmentservice.property.PropertyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PropertyController.class)
class PropertyControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private PropertyService service;

    private final UUID userId = UUID.randomUUID();
    private final UUID id = UUID.randomUUID();

    @Test
    void getAll_isInZloty_unlessAskedOtherwise() throws Exception {
        PropertyResponseDTO flat = new PropertyResponseDTO();
        flat.setName("My flat");
        when(service.getAll(userId, "PLN")).thenReturn(List.of(flat));

        mockMvc.perform(get("/api/properties").header("X-User-Id", userId))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("My flat"));
        mockMvc.perform(get("/api/properties").param("currency", "GBP").header("X-User-Id", userId))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getDays_returns400_withoutAPeriod() throws Exception {
        mockMvc.perform(get("/api/properties/days").header("X-User-Id", userId)).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/properties/days").param("from", "2026-01-01").param("to", "2026-01-31").header("X-User-Id", userId))
                .andExpect(status().isOk());
        verify(service).getDays(userId, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), "PLN");
    }

    @Test
    void addresses_areFoundStepByStep() throws Exception {
        when(service.findTowns("Gdy")).thenReturn(List.of(new TownResponseDTO("0934100", "Gdynia", "pomorskie")));
        when(service.findStreets("0934100")).thenReturn(List.of(new StreetResponseDTO("06285", "Gryfa Pomorskiego")));
        when(service.findNumbers(any())).thenReturn(List.of(new HouseNumberResponseDTO("81", new PlaceDTO("Zmyślona 81", "486993.22", "637005.05"))));

        mockMvc.perform(get("/api/properties/towns").param("name", "Gdy").header("X-User-Id", userId))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].where").value("pomorskie"));
        mockMvc.perform(get("/api/properties/towns/0934100/streets").header("X-User-Id", userId))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("Gryfa Pomorskiego"));
        send(post("/api/properties/house-numbers"), "{\"townId\": \"0934100\", \"streetId\": \"06285\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].place.north").value("486993.22"));
    }

    @Test
    void addresses_areRefused_whenTheIdsCantBeReal() throws Exception {
        mockMvc.perform(get("/api/properties/towns/Gdynia/streets").header("X-User-Id", userId)).andExpect(status().isNotFound());
        send(post("/api/properties/house-numbers"), "{\"townId\": \"1&ulic=2\"}").andExpect(status().isBadRequest());
        send(post("/api/properties/house-numbers"), "{}").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void addresses_giveTheReason_whenTheLookupIsDown() throws Exception {
        when(service.findStreets("0934100")).thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The address lookup isn't answering."));

        mockMvc.perform(get("/api/properties/towns/0934100/streets").header("X-User-Id", userId))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.detail").value("The address lookup isn't answering."));
    }

    @Test
    void add_returnsTheNewId() throws Exception {
        when(service.add(eq(userId), any())).thenReturn(id);

        send(post("/api/properties"), "{\"type\": \"FLAT\", \"name\": \"My flat\", \"value\": 500000}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void add_returns400_whenSomethingCantBeTrue() throws Exception {
        for (String wrong : List.of("\"type\": \"CASTLE\", \"name\": \"A\"", "\"type\": \"FLAT\", \"name\": \" \"",
                "\"type\": \"FLAT\", \"name\": \"A\", \"area\": 0", "\"type\": \"FLAT\", \"name\": \"A\", \"sharePct\": 101",
                "\"type\": \"FLAT\", \"name\": \"A\", \"value\": -5",
                "\"type\": \"FLAT\", \"name\": \"A\", \"place\": {\"address\": \"Paris\", \"north\": \"48\", \"east\": \"2\"}",
                "\"type\": \"FLAT\", \"name\": \"A\", \"place\": {\"address\": \"Here\", \"north\": \"x\", \"east\": \"y\"}")) {
            send(post("/api/properties"), "{" + wrong + "}").andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void changes_return204() throws Exception {
        send(put("/api/properties/{id}", id), "{\"name\": \"My flat\", \"sharePct\": 50}").andExpect(status().isNoContent());
        send(post("/api/properties/{id}/values", id), "{\"date\": \"2026-12-29\", \"value\": 500000}").andExpect(status().isNoContent());
        mockMvc.perform(post("/api/properties/{id}/estimate", id).header("X-User-Id", userId)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/properties/{id}/values/2026-12-29", id).header("X-User-Id", userId)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/properties/{id}", id).header("X-User-Id", userId)).andExpect(status().isNoContent());

        verify(service).removeValue(userId, id, LocalDate.of(2026, 12, 29));
        verify(service).remove(userId, id);
    }

    @Test
    void estimate_returns502WithTheReason_whenTheRegisterIsDown() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The register of prices isn't answering."))
                .when(service).estimate(userId, id);

        mockMvc.perform(post("/api/properties/{id}/estimate", id).header("X-User-Id", userId))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.detail").value("The register of prices isn't answering."));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mockMvc.perform(request.header("X-User-Id", userId).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

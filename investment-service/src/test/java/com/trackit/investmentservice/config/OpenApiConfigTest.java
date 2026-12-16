package com.trackit.investmentservice.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

//The web app generates its types from this description
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiConfigTest {

    private static final String BATCH = "$.components.schemas.ImportBatchResponseDTO";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void apiDocs_requireEveryResponseField_andShowWhichCanBeNull() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(BATCH + ".required", hasItems("id", "status", "failureReason")))
                .andExpect(jsonPath(BATCH + ".properties.filename.type").value("string"))
                .andExpect(jsonPath(BATCH + ".properties.failureReason.type", containsInAnyOrder("string", "null")));
    }

    @Test
    void apiDocs_listPossibleValues_forFieldsWithAFixedSet() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(BATCH + ".properties.status.enum",
                        contains("PENDING", "PROCESSING", "COMPLETED", "FAILED", "CANCELLED")));
    }
}

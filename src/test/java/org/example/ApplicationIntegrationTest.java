package org.example;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Starts the whole application with the real data file and calls it end to end. */
@SpringBootTest
@AutoConfigureMockMvc
class ApplicationIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void nodeDetailsFromRealData() throws Exception {
        mvc.perform(get("/api/graph/nodes/N4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value(2))
                .andExpect(jsonPath("$.parentChain[*].id").value(org.hamcrest.Matchers.contains("N1", "N2")))
                .andExpect(jsonPath("$.children[*].id").value(org.hamcrest.Matchers.contains("N8", "N9")))
                .andExpect(jsonPath("$.transactions[0].amount").value(1800.0))
                .andExpect(jsonPath("$.transactions[0].timestamp").isString());
    }

    @Test
    void orphanFromRealData() throws Exception {
        mvc.perform(get("/api/graph/nodes/N19"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value(0))
                .andExpect(jsonPath("$.isRoot").value(true))
                .andExpect(jsonPath("$.parentChain", hasSize(0)));
    }

    @Test
    void levelAggregatesFromRealData() throws Exception {
        mvc.perform(get("/api/graph/nodes/N1/level-aggregates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.levels", hasSize(4)))
                .andExpect(jsonPath("$.levels[3].nodeCount").value(6))
                .andExpect(jsonPath("$.levels[3].totalAmount").value(105750.0));
    }

    @Test
    void healthIsUpWithGraphDataDetails() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.graphData.details.nodes").value(20));
    }

    @Test
    void openApiDocsListTheEndpoints() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Transaction Graph Node Explorer API"))
                .andExpect(jsonPath("$.paths['/api/graph/nodes/{id}']").exists())
                .andExpect(jsonPath("$.paths['/api/graph/nodes/{id}/level-aggregates']").exists())
                .andExpect(jsonPath("$.paths['/api/graph/nodes/{id}/children-transactions']").exists());
    }
}

package org.example.controller;

import org.example.dto.NodeDetailsResponse;
import org.example.exception.CycleDetectedException;
import org.example.exception.NodeNotFoundException;
import org.example.service.GraphNodeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the HTTP layer only (the service is mocked): URLs, parameter validation,
 * JSON field names and how errors turn into status codes.
 */
@WebMvcTest(GraphNodeController.class)
class GraphNodeControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private GraphNodeService service;

    @Test
    void returnsNodeWithIsRootAndIsLeafFieldNames() throws Exception {
        when(service.getNodeDetails("N1", 1)).thenReturn(NodeDetailsResponse.builder()
                .id("N1").level(0).root(true).leaf(false)
                .parentChain(List.of()).children(List.of()).transactions(List.of())
                .nextLevelTransactions(Map.of())
                .build());

        mvc.perform(get("/api/graph/nodes/N1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("N1"))
                .andExpect(jsonPath("$.isRoot").value(true))
                .andExpect(jsonPath("$.isLeaf").value(false))
                .andExpect(jsonPath("$.childrenTree").doesNotExist());
    }

    @Test
    void maxDepthDefaultsToOne() throws Exception {
        when(service.getNodeDetails(anyString(), anyInt())).thenReturn(new NodeDetailsResponse());

        mvc.perform(get("/api/graph/nodes/N1")).andExpect(status().isOk());

        verify(service).getNodeDetails("N1", 1);
    }

    @Test
    void unknownNodeReturns404Json() throws Exception {
        when(service.getNodeDetails("N999", 1)).thenThrow(new NodeNotFoundException("N999"));

        mvc.perform(get("/api/graph/nodes/N999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NODE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Graph node N999 does not exist"));
    }

    @Test
    void maxDepthOutOfRangeReturns400WithoutCallingService() throws Exception {
        for (String bad : List.of("0", "6", "-1")) {
            mvc.perform(get("/api/graph/nodes/N1").param("maxDepth", bad))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("INVALID_REQUEST"))
                    .andExpect(jsonPath("$.message").value("maxDepth must be between 1 and 5"));
        }
        verifyNoInteractions(service);
    }

    @Test
    void nonNumericMaxDepthReturns400() throws Exception {
        mvc.perform(get("/api/graph/nodes/N1").param("maxDepth", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"));
    }

    @Test
    void negativeAmountFilterReturns400() throws Exception {
        mvc.perform(get("/api/graph/nodes/N1/children-transactions").param("minAmount", "-5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("minAmount must be zero or positive"));
        verifyNoInteractions(service);
    }

    @Test
    void cycleReturns500Json() throws Exception {
        when(service.getLevelAggregates(any())).thenThrow(new CycleDetectedException("Cycle detected"));

        mvc.perform(get("/api/graph/nodes/N1/level-aggregates"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("CYCLE_DETECTED"));
    }
}

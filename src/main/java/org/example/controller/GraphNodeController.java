package org.example.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.example.dto.ChildrenTransactionsResponse;
import org.example.dto.LevelAggregatesResponse;
import org.example.dto.NodeDetailsResponse;
import org.example.service.GraphNodeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

import static org.example.service.GraphNodeService.MAX_DEPTH;
import static org.example.service.GraphNodeService.MIN_DEPTH;

/**
 * HTTP layer only: maps URLs and query parameters to service calls.
 *
 * Parameters are validated with Bean Validation annotations (@Min, @Max, @PositiveOrZero).
 * Spring checks them before the method runs; a failure becomes a 400 via GlobalExceptionHandler.
 */
@Tag(name = "Graph nodes", description = "Explore nodes, their hierarchy and their transactions")
@RestController
@RequestMapping("/api/graph/nodes")
@RequiredArgsConstructor
public class GraphNodeController {

    private static final String DEPTH_MESSAGE =
            "maxDepth must be between " + MIN_DEPTH + " and " + MAX_DEPTH;

    private final GraphNodeService service;

    @Operation(summary = "Get a node with its level, ancestors, children and transactions",
            description = "With maxDepth > 1 a nested childrenTree is added, that many levels deep.")
    @GetMapping("/{id}")
    public NodeDetailsResponse getNode(
            @Parameter(description = "Node id", example = "N4")
            @PathVariable String id,
            @Parameter(description = "Depth of the childrenTree (1 = direct children only, no tree)")
            @RequestParam(defaultValue = "1")
            @Min(value = MIN_DEPTH, message = DEPTH_MESSAGE)
            @Max(value = MAX_DEPTH, message = DEPTH_MESSAGE) int maxDepth) {
        return service.getNodeDetails(id, maxDepth);
    }

    @Operation(summary = "Per-level totals for the node's whole subtree",
            description = "totalAmount = credits + debits (gross); creditAmount, debitAmount and netAmount are also given.")
    @GetMapping("/{id}/level-aggregates")
    public LevelAggregatesResponse getLevelAggregates(
            @Parameter(description = "Node id", example = "N1")
            @PathVariable String id) {
        return service.getLevelAggregates(id);
    }

    @Operation(summary = "Transactions of the node's direct children, filtered",
            description = "All filters are optional and combined with AND.")
    @GetMapping("/{id}/children-transactions")
    public ChildrenTransactionsResponse getChildrenTransactions(
            @Parameter(description = "Node id", example = "N1")
            @PathVariable String id,
            @Parameter(description = "Only amounts >= this")
            @RequestParam(required = false)
            @PositiveOrZero(message = "minAmount must be zero or positive") BigDecimal minAmount,
            @Parameter(description = "Only amounts <= this")
            @RequestParam(required = false)
            @PositiveOrZero(message = "maxAmount must be zero or positive") BigDecimal maxAmount,
            @Parameter(description = "POS, ATM, TRANSFER or SALARY (case-insensitive)", example = "POS")
            @RequestParam(required = false) String txnType) {
        return service.getChildrenTransactions(id, minAmount, maxAmount, txnType);
    }
}

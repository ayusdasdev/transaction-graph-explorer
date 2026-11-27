package org.example.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * The JSON body returned by GET /api/graph/nodes/{id}.
 *
 * Example:
 * {
 *   "id": "N2", "parentId": "N1", "name": "Node 2", "accountNumber": "ACC1002",
 *   "level": 1, "isRoot": false, "isLeaf": false,
 *   "parentChain": [ { "id": "N1", ... } ],
 *   "children": [ { "id": "N4", ... }, { "id": "N5", ... } ],
 *   "transactions": [ ... ],
 *   "nextLevelTransactions": { "N4": [ ... ], "N5": [ ... ] }
 * }
 *
 * Build one with: NodeDetailsResponse.builder().id("N2").level(1)....build();
 */
@Data
@JsonPropertyOrder({"id", "parentId", "name", "accountNumber", "level", "isRoot", "isLeaf",
        "parentChain", "children", "transactions", "nextLevelTransactions", "childrenTree"})
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NodeDetailsResponse {

    // 1. node details
    private String id;
    private String parentId;
    private String name;
    private String accountNumber;

    // 2. position in the hierarchy
    private int level;

    @JsonProperty("isRoot")
    private boolean root;

    @JsonProperty("isLeaf")
    private boolean leaf;


    private List<NodeSummary> parentChain;

    private List<NodeSummary> children;

    private List<TransactionDto> transactions;

    private Map<String, List<TransactionDto>> nextLevelTransactions;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ChildTreeNode> childrenTree;

    /**
     * A short view of a node (no transactions), used in parentChain and children
     * so the response doesn't repeat every transaction of every related node.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NodeSummary {

        private String id;
        private String parentId;
        private String name;
        private String accountNumber;
    }
}

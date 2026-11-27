package org.example.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Body of GET /api/graph/nodes/{id}/children-transactions (§5.4):
 * the node's details and level, plus only the child transactions that pass the filters.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChildrenTransactionsResponse {

    private String id;
    private String parentId;
    private String name;
    private String accountNumber;
    private int level;
    private int matchCount;
    private Map<String, List<TransactionDto>> childTransactions;
}

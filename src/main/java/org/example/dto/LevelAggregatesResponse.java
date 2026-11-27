package org.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Body of GET /api/graph/nodes/{id}/level-aggregates (§5.2):
 * per-level totals for the whole subtree rooted at the requested node (the node itself included).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LevelAggregatesResponse {

    private String id;
    private String name;
    private int level;
    private List<LevelAggregate> levels;
}

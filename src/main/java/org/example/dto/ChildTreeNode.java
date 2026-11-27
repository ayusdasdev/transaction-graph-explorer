package org.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * One node in the nested childrenTree returned when maxDepth > 1 (§5.1).
 * Its own children are nested inside it, up to the requested depth.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChildTreeNode {

    private String id;
    private String name;
    private String accountNumber;
    private int level;
    private int transactionCount;
    private List<ChildTreeNode> children;
}

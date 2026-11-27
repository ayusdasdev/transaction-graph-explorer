package org.example.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One transaction that belongs to a graph node.
 * Field names match the JSON file exactly, so Jackson can fill them in automatically.
 *
 * Read-only: only getters, no setters. Jackson still fills the private fields when loading.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class NodeTransaction {

    private String txnId;
    private String direction;
    private String txnType;
    private BigDecimal amount;
    private String currency;
    private Instant timestamp;
    private String description;
}

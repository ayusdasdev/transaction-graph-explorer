package org.example.model;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One node in the transaction graph, exactly as it appears in the JSON file.
 * The hierarchy comes from parentId, which points to another node's id (null = root).
 *
 * Read-only: only getters, no setters. Jackson still fills the private fields when loading.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class GraphNode {

    private String id;
    private String parentId;
    private String name;
    private String accountNumber;

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    @Builder.Default
    private List<NodeTransaction> transactions = new ArrayList<>();

    /** Written by hand (Lombok skips it) so callers get a read-only view of the stored list. */
    public List<NodeTransaction> getTransactions() {
        return transactions == null ? List.of() : Collections.unmodifiableList(transactions);
    }
}

package org.example.model;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Matches the top level of the JSON file: { "nodes": [ ... ] }.
 * Only used while loading the file.
 */
@Getter
@NoArgsConstructor
public class GraphData {

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    private List<GraphNode> nodes = new ArrayList<>();
}

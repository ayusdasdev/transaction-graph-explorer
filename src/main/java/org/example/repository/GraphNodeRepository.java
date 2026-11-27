package org.example.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.model.GraphData;
import org.example.model.GraphNode;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Owns the graph data: loads the JSON file once at startup and keeps it in memory.
 *
 * The rest of the app only asks "give me node X" or "give me X's children" and never
 * knows the data came from a file. Moving to a database later means replacing only this class.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class GraphNodeRepository {

    private static final String DATA_FILE = "transactions-graph-nodes.json";

    private final ObjectMapper objectMapper;

    private final Map<String, GraphNode> nodeById = new HashMap<>();
    private final Map<String, List<GraphNode>> childrenByParentId = new HashMap<>();

    @PostConstruct
    void loadData() {
        GraphData data = readJsonFile();

        for (GraphNode node : data.getNodes()) {
            if (node.getId() == null) {
                log.warn("Skipping a node with no id (name: {})", node.getName());
                continue;
            }
            if (nodeById.putIfAbsent(node.getId(), node) != null) {
                log.warn("Duplicate node id {} - keeping the first one", node.getId());
            }
        }

        for (GraphNode node : data.getNodes()) {
            boolean isIndexedNode = node.getId() != null && nodeById.get(node.getId()) == node;
            if (isIndexedNode && node.getParentId() != null) {
                childrenByParentId
                        .computeIfAbsent(node.getParentId(), key -> new ArrayList<>())
                        .add(node);
            }
        }
        childrenByParentId.replaceAll((parentId, children) -> List.copyOf(children));

        log.info("Loaded {} graph nodes from {}", nodeById.size(), DATA_FILE);
    }

    private GraphData readJsonFile() {
        ClassPathResource resource = new ClassPathResource(DATA_FILE);
        try (InputStream in = resource.getInputStream()) {
            return objectMapper.readValue(in, GraphData.class);
        } catch (IOException e) {
            throw new IllegalStateException("Could not load " + DATA_FILE + " from the classpath", e);
        }
    }

    /** The node with this id, or empty if it is not in the dataset. */
    public Optional<GraphNode> findById(String id) {
        return Optional.ofNullable(nodeById.get(id));
    }

    /** Number of nodes loaded (used by the health check). */
    public int count() {
        return nodeById.size();
    }

    /** Direct children of this node (read-only), or an empty list if it has none. */
    public List<GraphNode> findChildren(String parentId) {
        return childrenByParentId.getOrDefault(parentId, List.of());
    }
}

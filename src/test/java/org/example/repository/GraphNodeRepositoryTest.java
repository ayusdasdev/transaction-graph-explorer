package org.example.repository;

import com.fasterxml.jackson.databind.json.JsonMapper;
import org.example.model.GraphNode;
import org.example.model.NodeTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Loads the real data file and checks it is parsed and indexed correctly. */
class GraphNodeRepositoryTest {

    private GraphNodeRepository repository;

    @BeforeEach
    void setUp() {
        repository = new GraphNodeRepository(JsonMapper.builder().findAndAddModules().build());
        repository.loadData();
    }

    @Test
    void loadsAllNodes() {
        assertThat(repository.count()).isEqualTo(20);
    }

    @Test
    void findsNodesById() {
        assertThat(repository.findById("N1")).get()
                .extracting(GraphNode::getName, GraphNode::getAccountNumber)
                .containsExactly("Node 1", "ACC1001");
        assertThat(repository.findById("N999")).isEmpty();
    }

    @Test
    void indexesDirectChildrenInFileOrder() {
        assertThat(repository.findChildren("N1")).extracting(GraphNode::getId).containsExactly("N2", "N3");
        assertThat(repository.findChildren("N8")).isEmpty();
    }

    @Test
    void keepsOrphanWithItsMissingParentId() {
        assertThat(repository.findById("N19")).get().extracting(GraphNode::getParentId).isEqualTo("N99");
        assertThat(repository.findById("N99")).isEmpty();
    }

    @Test
    void parsesAmountsExactlyAndTimestampsAsInstants() {
        NodeTransaction t1 = repository.findById("N1").orElseThrow().getTransactions().get(0);

        assertThat(t1.getTxnId()).isEqualTo("T1");
        assertThat(t1.getAmount()).isEqualByComparingTo("1050.0");
        assertThat(t1.getTimestamp()).isEqualTo(Instant.parse("2025-01-01T10:00:00Z"));
    }

    @Test
    void storedListsCannotBeModified() {
        GraphNode n1 = repository.findById("N1").orElseThrow();

        assertThatThrownBy(() -> n1.getTransactions().clear())
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> repository.findChildren("N1").clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }
}

package org.example.service;

import org.example.dto.ChildTreeNode;
import org.example.dto.ChildrenTransactionsResponse;
import org.example.dto.LevelAggregate;
import org.example.dto.LevelAggregatesResponse;
import org.example.dto.NodeDetailsResponse;
import org.example.dto.NodeDetailsResponse.NodeSummary;
import org.example.dto.TransactionDto;
import org.example.exception.CycleDetectedException;
import org.example.exception.InvalidRequestException;
import org.example.exception.NodeNotFoundException;
import org.example.mapper.NodeMapper;
import org.example.model.GraphNode;
import org.example.model.NodeTransaction;
import org.example.repository.GraphNodeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

/**
 * Unit tests for the graph logic, using a small hand-made graph:
 *
 *   R (root)                 O (orphan: parent "MISSING" does not exist)
 *   ├── A                    └── P
 *   │   └── C
 *   └── B
 */
@ExtendWith(MockitoExtension.class)
class GraphNodeServiceTest {

    @Mock
    private GraphNodeRepository repository;

    private GraphNodeService service;

    @BeforeEach
    void setUp() {
        service = new GraphNodeService(repository, new NodeMapper());
        givenNodes(
                node("R", null, txn("T1", "CREDIT", "SALARY", "100.10")),
                node("A", "R", txn("T2", "DEBIT", "POS", "0.10"), txn("T3", "CREDIT", "ATM", "0.20")),
                node("B", "R", txn("T4", "DEBIT", "POS", "50")),
                node("C", "A", txn("T5", "CREDIT", "TRANSFER", "10")),
                node("O", "MISSING"),
                node("P", "O"));
    }

    // ------------------------------------------------------------------ node details

    @Nested
    @DisplayName("getNodeDetails")
    class NodeDetails {

        @Test
        void rootNodeIsLevelZeroWithDirectChildrenOnly() {
            NodeDetailsResponse r = service.getNodeDetails("R", 1);

            assertThat(r.getLevel()).isZero();
            assertThat(r.isRoot()).isTrue();
            assertThat(r.isLeaf()).isFalse();
            assertThat(r.getParentChain()).isEmpty();
            assertThat(ids(r.getChildren())).containsExactly("A", "B");   // not C (grandchild)
        }

        @Test
        void deepNodeHasLevelAndParentChainOrderedFromRoot() {
            NodeDetailsResponse r = service.getNodeDetails("C", 1);

            assertThat(r.getLevel()).isEqualTo(2);
            assertThat(ids(r.getParentChain())).containsExactly("R", "A");
            assertThat(r.isRoot()).isFalse();
            assertThat(r.isLeaf()).isTrue();
        }

        @Test
        void nextLevelTransactionsAreGroupedByChildInChildOrder() {
            NodeDetailsResponse r = service.getNodeDetails("R", 1);

            assertThat(r.getNextLevelTransactions()).containsOnlyKeys("A", "B");
            assertThat(new ArrayList<>(r.getNextLevelTransactions().keySet())).containsExactly("A", "B");
            assertThat(r.getNextLevelTransactions().get("A")).extracting(TransactionDto::getTxnId)
                    .containsExactly("T2", "T3");
            assertThat(r.getTransactions()).extracting(TransactionDto::getTxnId).containsExactly("T1");
        }

        @Test
        void orphanIsTreatedAsRootAtLevelZero() {
            NodeDetailsResponse r = service.getNodeDetails("O", 1);

            assertThat(r.getLevel()).isZero();
            assertThat(r.isRoot()).isTrue();
            assertThat(r.getParentChain()).isEmpty();
            assertThat(r.isLeaf()).isFalse();                 // it still has child P
            assertThat(r.getParentId()).isEqualTo("MISSING"); // the original parentId is kept
        }

        @Test
        void childOfOrphanIsLevelOne() {
            NodeDetailsResponse r = service.getNodeDetails("P", 1);

            assertThat(r.getLevel()).isEqualTo(1);
            assertThat(ids(r.getParentChain())).containsExactly("O");
        }

        @Test
        void unknownNodeThrowsNotFound() {
            assertThatThrownBy(() -> service.getNodeDetails("N999", 1))
                    .isInstanceOf(NodeNotFoundException.class)
                    .hasMessage("Graph node N999 does not exist");
        }
    }

    // ------------------------------------------------------------------ children tree

    @Nested
    @DisplayName("childrenTree (maxDepth)")
    class ChildrenTree {

        @Test
        void maxDepthOneReturnsNoTree() {
            assertThat(service.getNodeDetails("R", 1).getChildrenTree()).isNull();
        }

        @Test
        void maxDepthTwoNestsGrandchildrenWithAbsoluteLevels() {
            List<ChildTreeNode> tree = service.getNodeDetails("R", 2).getChildrenTree();

            assertThat(tree).extracting(ChildTreeNode::getId).containsExactly("A", "B");
            ChildTreeNode a = tree.get(0);
            assertThat(a.getLevel()).isEqualTo(1);
            assertThat(a.getTransactionCount()).isEqualTo(2);
            assertThat(a.getChildren()).extracting(ChildTreeNode::getId).containsExactly("C");
            assertThat(a.getChildren().get(0).getLevel()).isEqualTo(2);
        }

        @Test
        void treeStopsAtMaxDepth() {
            givenNodes(node("L0", null), node("L1", "L0"), node("L2", "L1"), node("L3", "L2"));

            List<ChildTreeNode> tree = service.getNodeDetails("L0", 2).getChildrenTree();

            ChildTreeNode l2 = tree.get(0).getChildren().get(0);
            assertThat(l2.getId()).isEqualTo("L2");
            assertThat(l2.getChildren()).isEmpty();           // L3 is beyond depth 2
        }
    }

    // ------------------------------------------------------------------ cycles

    @Nested
    @DisplayName("cycle detection")
    class Cycles {

        @Test
        void cycleInParentChainIsDetected() {
            givenNodes(node("X", "Y"), node("Y", "X"));

            assertThatThrownBy(() -> service.getNodeDetails("X", 1))
                    .isInstanceOf(CycleDetectedException.class)
                    .hasMessageContaining("walking up from node X");
        }

        @Test
        void selfParentIsDetected() {
            givenNodes(node("S", "S"));

            assertThatThrownBy(() -> service.getNodeDetails("S", 1))
                    .isInstanceOf(CycleDetectedException.class);
        }

        @Test
        void cycleWhileWalkingDownIsDetected() {
            // a broken repository where D's child E lists D as its child again
            GraphNode d = node("D", null);
            GraphNode e = node("E", "D");
            lenient().when(repository.findById("D")).thenReturn(Optional.of(d));
            lenient().when(repository.findChildren("D")).thenReturn(List.of(e));
            lenient().when(repository.findChildren("E")).thenReturn(List.of(d));

            assertThatThrownBy(() -> service.getNodeDetails("D", 5))
                    .isInstanceOf(CycleDetectedException.class)
                    .hasMessageContaining("walking down");
            assertThatThrownBy(() -> service.getLevelAggregates("D"))
                    .isInstanceOf(CycleDetectedException.class);
        }
    }

    // ------------------------------------------------------------------ aggregates

    @Nested
    @DisplayName("getLevelAggregates")
    class Aggregates {

        @Test
        void totalsArePerLevelAndExact() {
            LevelAggregatesResponse r = service.getLevelAggregates("R");

            assertThat(r.getLevel()).isZero();
            assertThat(r.getLevels()).extracting(LevelAggregate::getLevel).containsExactly(0, 1, 2);
            assertThat(r.getLevels()).extracting(LevelAggregate::getNodeCount).containsExactly(1, 2, 1);
            assertThat(r.getLevels()).extracting(LevelAggregate::getTransactionCount).containsExactly(1, 3, 1);

            LevelAggregate level1 = r.getLevels().get(1);              // A (0.10 debit, 0.20 credit) + B (50 debit)
            assertThat(level1.getTotalAmount()).isEqualByComparingTo("50.30");   // no 50.300000001
            assertThat(level1.getCreditAmount()).isEqualByComparingTo("0.20");
            assertThat(level1.getDebitAmount()).isEqualByComparingTo("50.10");
            assertThat(level1.getNetAmount()).isEqualByComparingTo("-49.90");
        }

        @Test
        void levelsAreAbsoluteForANodeLowerInTheGraph() {
            LevelAggregatesResponse r = service.getLevelAggregates("A");

            assertThat(r.getLevel()).isEqualTo(1);
            assertThat(r.getLevels()).extracting(LevelAggregate::getLevel).containsExactly(1, 2);
        }

        @Test
        void leafHasSingleLevel() {
            assertThat(service.getLevelAggregates("C").getLevels()).hasSize(1);
        }
    }

    // ------------------------------------------------------------------ filters

    @Nested
    @DisplayName("getChildrenTransactions")
    class Filters {

        @Test
        void noFiltersReturnsAllChildTransactions() {
            ChildrenTransactionsResponse r = service.getChildrenTransactions("R", null, null, null);

            assertThat(r.getMatchCount()).isEqualTo(3);
            assertThat(r.getChildTransactions()).containsOnlyKeys("A", "B");
        }

        @Test
        void txnTypeIsCaseInsensitiveAndChildrenWithoutMatchesAreLeftOut() {
            ChildrenTransactionsResponse r = service.getChildrenTransactions("R", null, null, "atm");

            assertThat(r.getMatchCount()).isEqualTo(1);
            assertThat(r.getChildTransactions()).containsOnlyKeys("A");
        }

        @Test
        void amountRangeIsInclusive() {
            ChildrenTransactionsResponse r = service.getChildrenTransactions(
                    "R", new BigDecimal("0.20"), new BigDecimal("50"), null);

            assertThat(r.getChildTransactions().values()).flatExtracting(list -> list)
                    .extracting(TransactionDto::getTxnId).containsExactly("T3", "T4");
        }

        @Test
        void minGreaterThanMaxIsRejected() {
            assertThatThrownBy(() -> service.getChildrenTransactions(
                    "R", new BigDecimal("10"), new BigDecimal("1"), null))
                    .isInstanceOf(InvalidRequestException.class);
        }

        @Test
        void unknownTxnTypeIsRejected() {
            assertThatThrownBy(() -> service.getChildrenTransactions("R", null, null, "CASH"))
                    .isInstanceOf(InvalidRequestException.class)
                    .hasMessageContaining("POS, ATM, TRANSFER, SALARY");
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Makes the mocked repository behave like one loaded with these nodes. */
    private void givenNodes(GraphNode... nodes) {
        Map<String, GraphNode> byId = new HashMap<>();
        Map<String, List<GraphNode>> children = new LinkedHashMap<>();
        for (GraphNode n : nodes) {
            byId.put(n.getId(), n);
            if (n.getParentId() != null) {
                children.computeIfAbsent(n.getParentId(), k -> new ArrayList<>()).add(n);
            }
        }
        lenient().when(repository.findById(anyString()))
                .thenAnswer(call -> Optional.ofNullable(byId.get(call.<String>getArgument(0))));
        lenient().when(repository.findChildren(anyString()))
                .thenAnswer(call -> children.getOrDefault(call.<String>getArgument(0), List.of()));
    }

    private static GraphNode node(String id, String parentId, NodeTransaction... txns) {
        return GraphNode.builder()
                .id(id).parentId(parentId).name("Node " + id).accountNumber("ACC-" + id)
                .transactions(List.of(txns))
                .build();
    }

    private static NodeTransaction txn(String id, String direction, String type, String amount) {
        return NodeTransaction.builder()
                .txnId(id).direction(direction).txnType(type).amount(new BigDecimal(amount))
                .currency("INR").timestamp(Instant.parse("2025-01-01T10:00:00Z"))
                .build();
    }

    private static List<String> ids(List<NodeSummary> nodes) {
        return nodes.stream().map(NodeSummary::getId).toList();
    }
}

package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.dto.ChildTreeNode;
import org.example.dto.ChildrenTransactionsResponse;
import org.example.dto.LevelAggregate;
import org.example.dto.LevelAggregatesResponse;
import org.example.dto.NodeDetailsResponse;
import org.example.dto.TransactionDto;
import org.example.exception.CycleDetectedException;
import org.example.exception.InvalidRequestException;
import org.example.exception.NodeNotFoundException;
import org.example.mapper.NodeMapper;
import org.example.model.GraphNode;
import org.example.model.NodeTransaction;
import org.example.model.TxnType;
import org.example.repository.GraphNodeRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Answers questions about the graph. Data comes from GraphNodeRepository.
 *
 * Nothing about a node's position (level, ancestors, children) is stored in the file;
 * it is all worked out by following parentId links:
 *   - walking UP   gives the parentChain and the level
 *   - walking DOWN gives the children, the childrenTree and the per-level totals
 * Every walk keeps a visited set, so broken data (cycles) gives an error instead of an endless loop.
 */
@Service
@RequiredArgsConstructor
public class GraphNodeService {

    public static final int MIN_DEPTH = 1;
    public static final int MAX_DEPTH = 5;

    private final GraphNodeRepository repository;
    private final NodeMapper mapper;

    public NodeDetailsResponse getNodeDetails(String id, int maxDepth) {
        GraphNode node = findNode(id);

        List<GraphNode> parentChain = buildParentChain(node);
        int level = parentChain.size();

        List<GraphNode> children = repository.findChildren(node.getId());
        Map<String, List<TransactionDto>> nextLevelTransactions = new LinkedHashMap<>();
        for (GraphNode child : children) {
            nextLevelTransactions.put(child.getId(), mapper.toTransactionDtos(child.getTransactions()));
        }

        return NodeDetailsResponse.builder()
                .id(node.getId())
                .parentId(node.getParentId())
                .name(node.getName())
                .accountNumber(node.getAccountNumber())
                .level(level)
                .root(parentChain.isEmpty())
                .leaf(children.isEmpty())
                .parentChain(mapper.toSummaries(parentChain))
                .children(mapper.toSummaries(children))
                .transactions(mapper.toTransactionDtos(node.getTransactions()))
                .nextLevelTransactions(nextLevelTransactions)
                .childrenTree(maxDepth > 1 ? buildChildrenTree(node, level, maxDepth) : null)
                .build();
    }
    /**
     * Walks the whole subtree under the node one level at a time (breadth-first)
     * and adds up each level. The requested node itself is the first level.
     */
    public LevelAggregatesResponse getLevelAggregates(String id) {
        GraphNode node = findNode(id);
        int startLevel = buildParentChain(node).size();

        List<LevelAggregate> aggregates = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        visited.add(node.getId());

        List<GraphNode> currentLevel = List.of(node);
        int level = startLevel;
        while (!currentLevel.isEmpty()) {
            aggregates.add(aggregate(level, currentLevel));

            List<GraphNode> nextLevel = new ArrayList<>();
            for (GraphNode parent : currentLevel) {
                for (GraphNode child : repository.findChildren(parent.getId())) {
                    markVisited(child, visited);
                    nextLevel.add(child);
                }
            }
            currentLevel = nextLevel;
            level++;
        }

        return new LevelAggregatesResponse(node.getId(), node.getName(), startLevel, aggregates);
    }

    public ChildrenTransactionsResponse getChildrenTransactions(String id, BigDecimal minAmount,
                                                               BigDecimal maxAmount, String txnType) {
        Predicate<NodeTransaction> filter = buildFilter(minAmount, maxAmount, txnType);
        GraphNode node = findNode(id);
        int level = buildParentChain(node).size();

        Map<String, List<TransactionDto>> matching = new LinkedHashMap<>();
        int matchCount = 0;
        for (GraphNode child : repository.findChildren(node.getId())) {
            List<NodeTransaction> passed = child.getTransactions().stream().filter(filter).toList();
            if (!passed.isEmpty()) {
                matching.put(child.getId(), mapper.toTransactionDtos(passed));
                matchCount += passed.size();
            }
        }

        return ChildrenTransactionsResponse.builder()
                .id(node.getId())
                .parentId(node.getParentId())
                .name(node.getName())
                .accountNumber(node.getAccountNumber())
                .level(level)
                .matchCount(matchCount)
                .childTransactions(matching)
                .build();
    }

    private GraphNode findNode(String id) {
        return repository.findById(id).orElseThrow(() -> new NodeNotFoundException(id));
    }

    /**
     * Follows parentId links upwards and returns the ancestors ordered root -> direct parent.
     *
     * Stops when:
     *   - parentId is null                 -> reached a real root
     *   - parentId points to a missing node -> reached an orphan, treated as a root (level 0)
     * Throws CycleDetectedException if a node is reached twice, so it can never loop forever.
     */
    private List<GraphNode> buildParentChain(GraphNode node) {
        List<GraphNode> chain = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        visited.add(node.getId());

        GraphNode current = node;
        while (current.getParentId() != null) {
            GraphNode parent = repository.findById(current.getParentId()).orElse(null);
            if (parent == null) {
                break;
            }
            if (!visited.add(parent.getId())) {
                throw new CycleDetectedException("Cycle detected while walking up from node "
                        + node.getId() + ": node " + parent.getId() + " was reached twice");
            }
            chain.add(parent);
            current = parent;
        }

        Collections.reverse(chain);
        return chain;
    }

    /** Nested children of the node, maxDepth levels deep (depth 1 = direct children). */
    private List<ChildTreeNode> buildChildrenTree(GraphNode node, int nodeLevel, int maxDepth) {
        Set<String> visited = new HashSet<>();
        visited.add(node.getId());
        return buildSubtree(node.getId(), nodeLevel + 1, 1, maxDepth, visited);
    }

    private List<ChildTreeNode> buildSubtree(String parentId, int level, int depth, int maxDepth,
                                             Set<String> visited) {
        List<ChildTreeNode> result = new ArrayList<>();
        for (GraphNode child : repository.findChildren(parentId)) {
            markVisited(child, visited);
            List<ChildTreeNode> grandChildren = depth < maxDepth
                    ? buildSubtree(child.getId(), level + 1, depth + 1, maxDepth, visited)
                    : List.of();
            result.add(mapper.toTreeNode(child, level, grandChildren));
        }
        return result;
    }

    /** Remembers a node during a downward walk; seeing it twice means the data has a cycle. */
    private void markVisited(GraphNode node, Set<String> visited) {
        if (!visited.add(node.getId())) {
            throw new CycleDetectedException("Cycle detected while walking down the graph: node "
                    + node.getId() + " was reached twice");
        }
    }

    private LevelAggregate aggregate(int level, List<GraphNode> nodes) {
        int transactionCount = 0;
        BigDecimal credit = BigDecimal.ZERO;
        BigDecimal debit = BigDecimal.ZERO;

        for (GraphNode node : nodes) {
            for (NodeTransaction txn : node.getTransactions()) {
                transactionCount++;
                BigDecimal amount = txn.getAmount() == null ? BigDecimal.ZERO : txn.getAmount();
                if ("DEBIT".equalsIgnoreCase(txn.getDirection())) {
                    debit = debit.add(amount);
                } else {
                    credit = credit.add(amount);
                }
            }
        }

        return new LevelAggregate(level, nodes.size(), transactionCount,
                credit.add(debit), credit, debit, credit.subtract(debit));
    }

    /** Builds the filter for §5.4; every filter is optional and they are combined with AND. */
    private Predicate<NodeTransaction> buildFilter(BigDecimal minAmount, BigDecimal maxAmount, String txnType) {
        if (minAmount != null && maxAmount != null && minAmount.compareTo(maxAmount) > 0) {
            throw new InvalidRequestException(
                    "minAmount (" + minAmount + ") must not be greater than maxAmount (" + maxAmount + ")");
        }

        Predicate<NodeTransaction> filter = txn -> true;
        if (minAmount != null) {
            filter = filter.and(txn -> txn.getAmount() != null && txn.getAmount().compareTo(minAmount) >= 0);
        }
        if (maxAmount != null) {
            filter = filter.and(txn -> txn.getAmount() != null && txn.getAmount().compareTo(maxAmount) <= 0);
        }
        if (txnType != null && !txnType.isBlank()) {
            TxnType type = TxnType.parse(txnType).orElseThrow(() -> new InvalidRequestException(
                    "txnType must be one of " + TxnType.allowedValues() + ", got '" + txnType + "'"));
            filter = filter.and(txn -> type.name().equalsIgnoreCase(txn.getTxnType()));
        }
        return filter;
    }
}

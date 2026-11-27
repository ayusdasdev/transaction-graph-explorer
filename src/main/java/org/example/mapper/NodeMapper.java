package org.example.mapper;

import org.example.dto.ChildTreeNode;
import org.example.dto.NodeDetailsResponse.NodeSummary;
import org.example.dto.TransactionDto;
import org.example.model.GraphNode;
import org.example.model.NodeTransaction;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Converts internal model objects into API response objects.
 * Keeping this here means the dto package never depends on the model package.
 */
@Component
public class NodeMapper {

    public NodeSummary toSummary(GraphNode node) {
        return new NodeSummary(node.getId(), node.getParentId(), node.getName(), node.getAccountNumber());
    }

    public List<NodeSummary> toSummaries(List<GraphNode> nodes) {
        return nodes.stream().map(this::toSummary).toList();
    }

    public TransactionDto toTransactionDto(NodeTransaction txn) {
        return new TransactionDto(txn.getTxnId(), txn.getDirection(), txn.getTxnType(), txn.getAmount(),
                txn.getCurrency(), txn.getTimestamp(), txn.getDescription());
    }

    public List<TransactionDto> toTransactionDtos(List<NodeTransaction> txns) {
        return txns.stream().map(this::toTransactionDto).toList();
    }

    public ChildTreeNode toTreeNode(GraphNode node, int level, List<ChildTreeNode> children) {
        return new ChildTreeNode(node.getId(), node.getName(), node.getAccountNumber(),
                level, node.getTransactions().size(), children);
    }
}

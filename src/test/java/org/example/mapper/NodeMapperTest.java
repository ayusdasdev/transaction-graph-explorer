package org.example.mapper;

import org.example.dto.TransactionDto;
import org.example.model.NodeTransaction;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class NodeMapperTest {

    private final NodeMapper mapper = new NodeMapper();

    @Test
    void copiesEveryTransactionField() {
        NodeTransaction txn = NodeTransaction.builder()
                .txnId("T1").direction("CREDIT").txnType("SALARY").amount(new BigDecimal("1050.50"))
                .currency("INR").timestamp(Instant.parse("2025-01-01T10:00:00Z")).description("Salary")
                .build();

        TransactionDto dto = mapper.toTransactionDto(txn);

        assertThat(dto).usingRecursiveComparison().isEqualTo(txn);
    }
}

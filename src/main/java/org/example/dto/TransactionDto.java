package org.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A transaction as the API returns it.
 *
 * Kept separate from model.NodeTransaction so the internal model can change
 * without silently changing the JSON that clients receive.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TransactionDto {

    private String txnId;
    private String direction;
    private String txnType;
    private BigDecimal amount;
    private String currency;
    private Instant timestamp;
    private String description;
}

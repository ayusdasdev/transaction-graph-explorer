package org.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Totals for one level of a subtree (§5.2).
 *
 * totalAmount  = sum of ALL transaction amounts on this level (credits + debits, gross)
 * creditAmount = sum of CREDIT amounts
 * debitAmount  = sum of DEBIT amounts
 * netAmount    = creditAmount - debitAmount
 *
 * BigDecimal is used so sums are exact (no 5250.000000001 style results).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LevelAggregate {

    private int level;
    private int nodeCount;
    private int transactionCount;
    private BigDecimal totalAmount;
    private BigDecimal creditAmount;
    private BigDecimal debitAmount;
    private BigDecimal netAmount;
}

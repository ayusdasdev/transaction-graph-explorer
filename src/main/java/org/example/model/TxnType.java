package org.example.model;

import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Collectors;

/** The transaction types the txnType filter accepts. */
public enum TxnType {
    POS, ATM, TRANSFER, SALARY;

    /** Case-insensitive lookup: "pos", "POS" and " Pos " all give POS. */
    public static Optional<TxnType> parse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String wanted = value.trim();
        return Arrays.stream(values())
                .filter(type -> type.name().equalsIgnoreCase(wanted))
                .findFirst();
    }

    /** "POS, ATM, TRANSFER, SALARY" - used in error messages. */
    public static String allowedValues() {
        return Arrays.stream(values()).map(Enum::name).collect(Collectors.joining(", "));
    }
}

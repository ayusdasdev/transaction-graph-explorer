package org.example.exception;

/**
 * Thrown when following parentId links (up or down) reaches a node already seen,
 * e.g. N2 -> N5 -> N2. Mapped to HTTP 500, because the data is broken, not the request.
 */
public class CycleDetectedException extends RuntimeException {

    public CycleDetectedException(String message) {
        super(message);
    }
}

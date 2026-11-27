package org.example.exception;

/** Thrown when a request parameter has a bad value (e.g. maxDepth=99). Mapped to HTTP 400. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}

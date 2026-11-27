package org.example.exception;

import lombok.extern.slf4j.Slf4j;
import org.example.dto.ApiError;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * Turns exceptions thrown anywhere in the app into clean JSON error responses,
 * so controllers and services can just throw and not worry about HTTP details.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NodeNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(NodeNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "NODE_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ApiError> handleInvalidRequest(InvalidRequestException ex) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", ex.getMessage());
    }

    /** A query parameter that can't be converted, e.g. maxDepth=abc or minAmount=lots. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String expected = ex.getRequiredType() == null ? "a different type" : ex.getRequiredType().getSimpleName();
        String message = "Parameter '" + ex.getName() + "' has invalid value '" + ex.getValue()
                + "' (expected " + expected + ")";
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
    }

    /** A @Min / @Max / @PositiveOrZero rule on a controller parameter failed, e.g. maxDepth=9. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiError> handleValidation(HandlerMethodValidationException ex) {
        String message = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream())
                .map(MessageSourceResolvable::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
    }

    @ExceptionHandler(CycleDetectedException.class)
    public ResponseEntity<ApiError> handleCycle(CycleDetectedException ex) {
        log.error("Data error: {}", ex.getMessage());
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "CYCLE_DETECTED", ex.getMessage());
    }

    /** Anything else, so every error still comes back in the same JSON shape. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOther(Exception ex) {
        if (ex instanceof ErrorResponse springError) {
            HttpStatusCode status = springError.getStatusCode();
            return error(status, "HTTP_" + status.value(), ex.getMessage());
        }
        log.error("Unexpected error", ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Unexpected server error");
    }

    private ResponseEntity<ApiError> error(HttpStatusCode status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiError(code, message));
    }
}

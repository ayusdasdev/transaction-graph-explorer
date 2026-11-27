package org.example.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * JSON body for every error, e.g.
 * { "error": "NODE_NOT_FOUND", "message": "Graph node N999 does not exist" }
 *
 * (Named ApiError rather than ErrorResponse to avoid clashing with Spring's own
 * org.springframework.web.ErrorResponse interface.)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiError {

    private String error;
    private String message;
}

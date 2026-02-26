package com.orderservice.orderservice.exception;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Standard error response body for API errors.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ErrorResponse {

    private int status;
    private String message;
    private List<String> errors;

    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}

package com.orderservice.orderservice.exception;

/**
 * Exception thrown when a user attempts to access an order they do not own.
 */
public class OrderAccessDeniedException extends RuntimeException {

    public OrderAccessDeniedException(String message) {
        super(message);
    }
}

package com.orderservice.orderservice.domain;

/**
 * Enum representing the lifecycle status of an order.
 */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    PREPARING,
    READY,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED
}

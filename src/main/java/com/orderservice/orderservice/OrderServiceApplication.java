package com.orderservice.orderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main application class for Order Service.
 *
 * This service provides:
 * - Order creation and lifecycle management
 * - Order item management
 * - Order status tracking
 * - Order history and queries
 *
 * Data is stored in PostgreSQL.
 */
@SpringBootApplication
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}

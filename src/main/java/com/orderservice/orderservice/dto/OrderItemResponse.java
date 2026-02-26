package com.orderservice.orderservice.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * DTO for returning order item details in API responses.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItemResponse {

    private UUID id;
    private UUID menuItemId;
    private String menuItemName;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
    private String specialInstructions;
}

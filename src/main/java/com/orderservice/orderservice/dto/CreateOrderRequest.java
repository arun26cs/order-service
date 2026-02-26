package com.orderservice.orderservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.*;

import java.util.List;

/**
 * DTO for creating a new order.
 * Note: userId is NOT included here — it is extracted from the authenticated
 * user's JWT token (the "sub" claim) in the controller layer.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateOrderRequest {

    @NotEmpty(message = "Order must contain at least one item")
    @Valid
    private List<CreateOrderItemRequest> items;

    private String deliveryAddress;

    private String specialInstructions;
}

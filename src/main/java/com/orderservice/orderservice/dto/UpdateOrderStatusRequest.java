package com.orderservice.orderservice.dto;

import com.orderservice.orderservice.domain.OrderStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;

/**
 * DTO for updating the status of an order.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateOrderStatusRequest {

    @NotNull(message = "Status is required")
    private OrderStatus status;
}

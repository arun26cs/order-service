package com.orderservice.orderservice.service;

import com.orderservice.orderservice.domain.Order;
import com.orderservice.orderservice.domain.OrderItem;
import com.orderservice.orderservice.domain.OrderStatus;
import com.orderservice.orderservice.dto.*;
import com.orderservice.orderservice.exception.OrderAccessDeniedException;
import com.orderservice.orderservice.exception.OrderNotFoundException;
import com.orderservice.orderservice.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service layer for order business logic.
 *
 * User context enforcement:
 * - userId is always derived from the authenticated JWT token (never from the request body)
 * - Regular users can only access/modify their own orders
 * - Staff/manager/admin roles can access any order
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepository;

    /**
     * Create a new order.
     * The userId comes from the authenticated JWT token's "sub" claim.
     */
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request, UUID userId) {
        log.info("Creating order for user: {}", userId);

        Order order = Order.builder()
                .userId(userId)
                .deliveryAddress(request.getDeliveryAddress())
                .specialInstructions(request.getSpecialInstructions())
                .status(OrderStatus.PENDING)
                .totalAmount(BigDecimal.ZERO)
                .build();

        // Add items
        BigDecimal total = BigDecimal.ZERO;
        for (CreateOrderItemRequest itemReq : request.getItems()) {
            BigDecimal subtotal = itemReq.getUnitPrice().multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            OrderItem item = OrderItem.builder()
                    .menuItemId(itemReq.getMenuItemId())
                    .menuItemName(itemReq.getMenuItemName())
                    .quantity(itemReq.getQuantity())
                    .unitPrice(itemReq.getUnitPrice())
                    .subtotal(subtotal)
                    .specialInstructions(itemReq.getSpecialInstructions())
                    .build();
            order.addItem(item);
            total = total.add(subtotal);
        }
        order.setTotalAmount(total);

        Order saved = orderRepository.save(order);
        log.info("Order created with ID: {}", saved.getId());
        return mapToResponse(saved);
    }

    /**
     * Get an order by ID.
     * Enforces ownership: regular users can only view their own orders.
     *
     * @param orderId         the order to retrieve
     * @param authenticatedUserId the authenticated user's UUID from JWT
     * @param isStaff         true if the user has staff/manager/admin role
     */
    public OrderResponse getOrderById(UUID orderId, UUID authenticatedUserId, boolean isStaff) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        enforceOwnership(order, authenticatedUserId, isStaff);
        return mapToResponse(order);
    }

    /**
     * Get all orders for a user.
     * Regular users can only query their own orders.
     * Staff/manager/admin can query any user's orders.
     *
     * @param targetUserId       the user whose orders to retrieve
     * @param authenticatedUserId the authenticated user's UUID from JWT
     * @param isStaff            true if the user has staff/manager/admin role
     */
    public List<OrderResponse> getOrdersByUserId(UUID targetUserId, UUID authenticatedUserId, boolean isStaff) {
        if (!isStaff && !targetUserId.equals(authenticatedUserId)) {
            throw new OrderAccessDeniedException("You can only view your own orders");
        }
        return orderRepository.findByUserIdOrderByCreatedAtDesc(targetUserId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Get orders by status.
     * Access restricted to staff/manager/admin (enforced by SecurityConfig).
     */
    public List<OrderResponse> getOrdersByStatus(OrderStatus status) {
        return orderRepository.findByStatus(status).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Update order status.
     * Access restricted to staff/manager/admin (enforced by SecurityConfig).
     */
    @Transactional
    public OrderResponse updateOrderStatus(UUID orderId, UpdateOrderStatusRequest request) {
        log.info("Updating order {} status to {}", orderId, request.getStatus());
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        order.setStatus(request.getStatus());
        Order updated = orderRepository.save(order);
        return mapToResponse(updated);
    }

    /**
     * Cancel an order.
     * Enforces ownership: regular users can only cancel their own orders.
     *
     * @param orderId             the order to cancel
     * @param authenticatedUserId the authenticated user's UUID from JWT
     * @param isStaff             true if the user has staff/manager/admin role
     */
    @Transactional
    public OrderResponse cancelOrder(UUID orderId, UUID authenticatedUserId, boolean isStaff) {
        log.info("Cancelling order: {}", orderId);
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        enforceOwnership(order, authenticatedUserId, isStaff);

        if (order.getStatus() == OrderStatus.DELIVERED) {
            throw new IllegalArgumentException("Cannot cancel a delivered order");
        }

        order.setStatus(OrderStatus.CANCELLED);
        Order updated = orderRepository.save(order);
        return mapToResponse(updated);
    }

    // --- Ownership enforcement ---

    /**
     * Ensures the authenticated user owns the order, or has a staff-level role.
     */
    private void enforceOwnership(Order order, UUID authenticatedUserId, boolean isStaff) {
        if (!isStaff && !order.getUserId().equals(authenticatedUserId)) {
            throw new OrderAccessDeniedException("You do not have permission to access this order");
        }
    }

    // --- Mapping helpers ---

    private OrderResponse mapToResponse(Order order) {
        return OrderResponse.builder()
                .id(order.getId())
                .userId(order.getUserId())
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                .deliveryAddress(order.getDeliveryAddress())
                .specialInstructions(order.getSpecialInstructions())
                .items(order.getItems().stream().map(this::mapItemToResponse).collect(Collectors.toList()))
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    private OrderItemResponse mapItemToResponse(OrderItem item) {
        return OrderItemResponse.builder()
                .id(item.getId())
                .menuItemId(item.getMenuItemId())
                .menuItemName(item.getMenuItemName())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .subtotal(item.getSubtotal())
                .specialInstructions(item.getSpecialInstructions())
                .build();
    }
}

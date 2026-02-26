package com.orderservice.orderservice.controller;

import com.orderservice.orderservice.domain.OrderStatus;
import com.orderservice.orderservice.dto.*;
import com.orderservice.orderservice.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller for order operations.
 * All endpoints require authentication. The authenticated user's ID is extracted
 * from the JWT "sub" claim (Keycloak user UUID) — never from the request body.
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    /**
     * Create a new order.
     * The userId is extracted from the JWT token's "sub" claim.
     */
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            JwtAuthenticationToken authentication) {
        UUID userId = UUID.fromString(authentication.getToken().getSubject());
        OrderResponse response = orderService.createOrder(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Get an order by ID.
     * Regular users can only view their own orders; staff/manager/admin can view any order.
     */
    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable UUID orderId,
            JwtAuthenticationToken authentication) {
        UUID userId = UUID.fromString(authentication.getToken().getSubject());
        boolean isStaff = hasStaffRole(authentication);
        return ResponseEntity.ok(orderService.getOrderById(orderId, userId, isStaff));
    }

    /**
     * Get all orders for the authenticated user.
     * Staff/manager/admin can query any user's orders via the userId path variable.
     * Regular users can only query their own orders.
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<OrderResponse>> getOrdersByUserId(
            @PathVariable UUID userId,
            JwtAuthenticationToken authentication) {
        UUID authenticatedUserId = UUID.fromString(authentication.getToken().getSubject());
        boolean isStaff = hasStaffRole(authentication);
        return ResponseEntity.ok(orderService.getOrdersByUserId(userId, authenticatedUserId, isStaff));
    }

    /**
     * Get orders by status.
     * Restricted to staff/manager/admin (enforced by SecurityConfig).
     */
    @GetMapping("/status/{status}")
    public ResponseEntity<List<OrderResponse>> getOrdersByStatus(@PathVariable OrderStatus status) {
        return ResponseEntity.ok(orderService.getOrdersByStatus(status));
    }

    /**
     * Update order status.
     * Restricted to staff/manager/admin (enforced by SecurityConfig).
     */
    @PatchMapping("/{orderId}/status")
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @PathVariable UUID orderId,
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        return ResponseEntity.ok(orderService.updateOrderStatus(orderId, request));
    }

    /**
     * Cancel an order.
     * Regular users can only cancel their own orders; staff/manager/admin can cancel any order.
     */
    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @PathVariable UUID orderId,
            JwtAuthenticationToken authentication) {
        UUID userId = UUID.fromString(authentication.getToken().getSubject());
        boolean isStaff = hasStaffRole(authentication);
        return ResponseEntity.ok(orderService.cancelOrder(orderId, userId, isStaff));
    }

    /**
     * Checks if the authenticated user has a staff-level role (staff, manager, or admin).
     */
    private boolean hasStaffRole(JwtAuthenticationToken authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_staff") || a.equals("ROLE_manager") || a.equals("ROLE_admin"));
    }
}

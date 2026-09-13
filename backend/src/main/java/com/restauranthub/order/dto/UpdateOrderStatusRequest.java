package com.restauranthub.order.dto;

import com.restauranthub.order.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for Admin order status updates.
 * Accepts target status and optional reason (mandatory when transitioning to CANCELLED).
 */
public record UpdateOrderStatusRequest(
        @NotNull(message = "Order status is required.")
        OrderStatus status,

        @Size(max = 500, message = "Reason cannot exceed 500 characters.")
        String reason
) {
    public UpdateOrderStatusRequest(OrderStatus status) {
        this(status, null);
    }
}

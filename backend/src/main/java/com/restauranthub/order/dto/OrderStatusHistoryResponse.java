package com.restauranthub.order.dto;

import com.restauranthub.order.OrderStatus;
import com.restauranthub.order.OrderStatusHistory;
import java.time.LocalDateTime;

/**
 * Safe public and administrative response DTO representing an order status audit trail item.
 * Omits internal user personal data, emails, and credentials.
 */
public record OrderStatusHistoryResponse(
        Long id,
        Long orderId,
        OrderStatus fromStatus,
        OrderStatus toStatus,
        String changedByRole,
        String note,
        LocalDateTime createdAt
) {
    public static OrderStatusHistoryResponse fromEntity(OrderStatusHistory history) {
        if (history == null) {
            return null;
        }
        return new OrderStatusHistoryResponse(
                history.getId(),
                history.getOrder() != null ? history.getOrder().getId() : null,
                history.getFromStatus(),
                history.getToStatus(),
                history.getChangedByRole(),
                history.getNote(),
                history.getCreatedAt()
        );
    }
}

package com.restauranthub.order.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.restauranthub.order.Order;
import com.restauranthub.order.OrderStatus;
import com.restauranthub.order.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response payload representing a complete customer order receipt with immutable delivery snapshot,
 * operational lifecycle timestamps, cancellation metadata, and audit trail.
 */
public record OrderResponse(
        Long id,
        String orderNumber,
        Long userId,
        String customerName,
        String customerEmail,
        OrderStatus status,
        PaymentMethod paymentMethod,
        BigDecimal subtotal,
        BigDecimal deliveryFee,
        BigDecimal total,
        OrderDeliveryResponse delivery,
        Integer estimatedDeliveryMinutes,
        LocalDateTime createdAt,
        List<OrderItemResponse> items,
        Long version,
        LocalDateTime confirmedAt,
        LocalDateTime preparingAt,
        LocalDateTime readyAt,
        LocalDateTime outForDeliveryAt,
        LocalDateTime deliveredAt,
        LocalDateTime cancelledAt,
        String cancellationReason,
        String cancelledByRole,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        String adminNote,
        List<OrderStatusHistoryResponse> statusHistory
) {
    /**
     * Backward-compatible 14-parameter constructor for existing tests and payloads.
     */
    public OrderResponse(
            Long id,
            String orderNumber,
            Long userId,
            String customerName,
            String customerEmail,
            OrderStatus status,
            PaymentMethod paymentMethod,
            BigDecimal subtotal,
            BigDecimal deliveryFee,
            BigDecimal total,
            OrderDeliveryResponse delivery,
            Integer estimatedDeliveryMinutes,
            LocalDateTime createdAt,
            List<OrderItemResponse> items
    ) {
        this(
                id,
                orderNumber,
                userId,
                customerName,
                customerEmail,
                status,
                paymentMethod,
                subtotal,
                deliveryFee,
                total,
                delivery,
                estimatedDeliveryMinutes,
                createdAt,
                items,
                0L,
                createdAt,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of()
        );
    }

    /**
     * Backward-compatible 19-parameter constructor for legacy test harnesses.
     */
    public OrderResponse(
            Long id,
            Long userId,
            OrderStatus status,
            PaymentMethod paymentMethod,
            BigDecimal subtotal,
            BigDecimal deliveryFee,
            BigDecimal total,
            String customerName,
            String customerEmail,
            String customerPhone,
            String addressLine1,
            String addressLine2,
            String city,
            String state,
            String postalCode,
            String deliveryInstructions,
            Integer estimatedDeliveryMinutes,
            LocalDateTime createdAt,
            List<OrderItemResponse> items
    ) {
        this(
                id,
                "RH-LEGACY-" + id,
                userId,
                customerName,
                customerEmail,
                status,
                paymentMethod,
                subtotal,
                deliveryFee,
                total,
                (addressLine1 != null || customerName != null)
                        ? new OrderDeliveryResponse(
                                customerName,
                                customerPhone,
                                addressLine1,
                                addressLine2,
                                null,
                                city,
                                state,
                                postalCode,
                                deliveryInstructions
                        )
                        : null,
                estimatedDeliveryMinutes,
                createdAt,
                items
        );
    }

    /**
     * Factory method for customer-facing views:
     * Guarantees that internal administrative notes and sensitive staff identifiers are omitted (null).
     */
    public static OrderResponse fromEntity(Order order) {
        return buildFromEntity(order, false);
    }

    /**
     * Factory method for administrative operations:
     * Includes internal operational adminNote.
     */
    public static OrderResponse fromEntityForAdmin(Order order) {
        return buildFromEntity(order, true);
    }

    private static OrderResponse buildFromEntity(Order order, boolean includeAdminNote) {
        if (order == null) {
            return null;
        }

        List<OrderItemResponse> itemResponses = order.getItems() != null
                ? order.getItems().stream().map(OrderItemResponse::fromEntity).toList()
                : List.of();

        OrderDeliveryResponse deliverySnapshot = null;
        if (order.hasDeliverySnapshot()) {
            deliverySnapshot = new OrderDeliveryResponse(
                    order.getRecipientName(),
                    order.getRecipientPhone(),
                    order.getAddressLine1(),
                    order.getAddressLine2(),
                    order.getLandmark(),
                    order.getCity(),
                    order.getState(),
                    order.getPincode(),
                    order.getDeliveryInstructions()
            );
        }

        String custName = order.getUser() != null ? order.getUser().getFullName() : order.getCustomerName();
        String custEmail = order.getUser() != null ? order.getUser().getEmail() : order.getCustomerEmail();

        List<OrderStatusHistoryResponse> historyList = order.getStatusHistory() != null
                ? order.getStatusHistory().stream().map(OrderStatusHistoryResponse::fromEntity).toList()
                : List.of();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUser() != null ? order.getUser().getId() : null,
                custName,
                custEmail,
                order.getStatus(),
                order.getPaymentMethod(),
                order.getSubtotal(),
                order.getDeliveryFee(),
                order.getTotal(),
                deliverySnapshot,
                order.getEstimatedDeliveryMinutes(),
                order.getCreatedAt(),
                itemResponses,
                order.getVersion(),
                order.getConfirmedAt() != null ? order.getConfirmedAt() : order.getCreatedAt(),
                order.getPreparingAt(),
                order.getReadyAt(),
                order.getOutForDeliveryAt(),
                order.getDeliveredAt(),
                order.getCancelledAt(),
                order.getCancellationReason(),
                order.getCancelledByRole(),
                includeAdminNote ? order.getAdminNote() : null,
                historyList
        );
    }
}

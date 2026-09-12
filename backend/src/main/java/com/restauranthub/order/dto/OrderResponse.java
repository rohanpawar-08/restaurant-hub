package com.restauranthub.order.dto;

import com.restauranthub.order.Order;
import com.restauranthub.order.OrderStatus;
import com.restauranthub.order.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response payload representing a complete customer order receipt with immutable delivery snapshot.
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
        List<OrderItemResponse> items
) {
    /**
     * Backward-compatible constructor for legacy test harnesses.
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

    public static OrderResponse fromEntity(Order order) {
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
                itemResponses
        );
    }
}

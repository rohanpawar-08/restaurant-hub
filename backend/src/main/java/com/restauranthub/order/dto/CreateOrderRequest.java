package com.restauranthub.order.dto;

import com.restauranthub.order.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Request payload for creating a customer order during checkout.
 * Monetary totals, user IDs, and initial statuses are excluded to prevent client manipulation.
 * Delivery and recipient contact details are captured in the immutable delivery snapshot.
 */
public record CreateOrderRequest(
        @NotEmpty(message = "Order must contain at least one item")
        @Valid
        List<OrderItemRequest> items,

        @NotNull(message = "Delivery details are required")
        @Valid
        OrderDeliveryRequest delivery,

        PaymentMethod paymentMethod
) {
    /**
     * Overloaded constructor supporting delivery-first parameter order.
     */
    public CreateOrderRequest(OrderDeliveryRequest delivery, PaymentMethod paymentMethod, List<OrderItemRequest> items) {
        this(items, delivery, paymentMethod);
    }

    /**
     * Overloaded constructor defaulting payment method to COD.
     */
    public CreateOrderRequest(List<OrderItemRequest> items, OrderDeliveryRequest delivery) {
        this(items, delivery, PaymentMethod.COD);
    }

    /**
     * Overloaded constructor for legacy test compatibility.
     */
    public CreateOrderRequest(
            String customerName,
            String customerEmail,
            String customerPhone,
            String addressLine1,
            String addressLine2,
            String city,
            String state,
            String postalCode,
            String deliveryInstructions,
            PaymentMethod paymentMethod,
            List<OrderItemRequest> items
    ) {
        this(
                items,
                new OrderDeliveryRequest(
                        customerName,
                        customerPhone,
                        addressLine1,
                        addressLine2,
                        null,
                        city,
                        state,
                        postalCode,
                        deliveryInstructions
                ),
                paymentMethod
        );
    }
}

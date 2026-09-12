package com.restauranthub.order.dto;

/**
 * Immutable delivery snapshot returned as part of OrderResponse.
 * Permanently reflects the delivery address and contact information captured at time of order creation.
 */
public record OrderDeliveryResponse(
        String recipientName,
        String phone,
        String addressLine1,
        String addressLine2,
        String landmark,
        String city,
        String state,
        String pincode,
        String deliveryInstructions
) {
}

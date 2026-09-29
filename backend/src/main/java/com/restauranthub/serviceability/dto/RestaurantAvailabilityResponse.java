package com.restauranthub.serviceability.dto;

import java.math.BigDecimal;

/**
 * Public, customer-safe response modeling current restaurant availability and serviceability.
 */
public record RestaurantAvailabilityResponse(
        Boolean acceptingOrders,
        Boolean currentlyOpen,
        Boolean pincodeServiceable,
        Boolean canPlaceOrder,
        BigDecimal minimumOrderAmount,
        BigDecimal deliveryFee,
        BigDecimal freeDeliveryThreshold,
        Integer estimatedDeliveryMinutes,
        String message
) {
}

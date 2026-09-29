package com.restauranthub.serviceability.exception;

import java.math.BigDecimal;

/**
 * Thrown when an order's subtotal is below the restaurant's configured minimum order amount.
 */
public class MinimumOrderAmountException extends RuntimeException {

    private final BigDecimal minimumOrderAmount;
    private final BigDecimal currentSubtotal;

    public MinimumOrderAmountException(BigDecimal minimumOrderAmount, BigDecimal currentSubtotal) {
        super(String.format("Minimum order amount is ₹%.2f.", minimumOrderAmount));
        this.minimumOrderAmount = minimumOrderAmount;
        this.currentSubtotal = currentSubtotal;
    }

    public BigDecimal getMinimumOrderAmount() {
        return minimumOrderAmount;
    }

    public BigDecimal getCurrentSubtotal() {
        return currentSubtotal;
    }
}

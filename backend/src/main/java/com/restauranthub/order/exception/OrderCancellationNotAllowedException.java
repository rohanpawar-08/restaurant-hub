package com.restauranthub.order.exception;

/**
 * Domain exception thrown when an order cancellation is rejected by business rules
 * (e.g. preparation has already started, or order is in a non-cancellable state).
 */
public class OrderCancellationNotAllowedException extends RuntimeException {

    public OrderCancellationNotAllowedException(String message) {
        super(message);
    }
}

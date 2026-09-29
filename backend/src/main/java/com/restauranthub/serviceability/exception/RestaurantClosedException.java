package com.restauranthub.serviceability.exception;

/**
 * Thrown when an order or availability check is attempted while the restaurant is closed
 * according to its weekly operating schedule.
 */
public class RestaurantClosedException extends RuntimeException {

    public RestaurantClosedException() {
        super("Restaurant is currently closed.");
    }

    public RestaurantClosedException(String message) {
        super(message);
    }
}

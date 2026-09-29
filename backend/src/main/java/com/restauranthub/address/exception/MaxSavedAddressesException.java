package com.restauranthub.address.exception;

/**
 * Thrown when a customer attempts to save more than the allowed limit (10) of addresses.
 */
public class MaxSavedAddressesException extends RuntimeException {

    public MaxSavedAddressesException() {
        super("You have reached the maximum limit of 10 saved addresses. Please delete an address before adding a new one.");
    }

    public MaxSavedAddressesException(String message) {
        super(message);
    }
}

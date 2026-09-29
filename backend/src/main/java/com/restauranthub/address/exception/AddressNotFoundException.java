package com.restauranthub.address.exception;

/**
 * Thrown when an address is not found or does not belong to the authenticated user.
 */
public class AddressNotFoundException extends RuntimeException {

    public AddressNotFoundException(Long addressId) {
        super(String.format("Address not found with id: %d", addressId));
    }

    public AddressNotFoundException(String message) {
        super(message);
    }
}

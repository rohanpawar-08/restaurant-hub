package com.restauranthub.serviceability.exception;

/**
 * Thrown when a PIN code does not match standard 6-digit format.
 */
public class InvalidPincodeException extends RuntimeException {

    public InvalidPincodeException(String message) {
        super(message);
    }
}

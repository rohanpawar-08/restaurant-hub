package com.restauranthub.serviceability.exception;

/**
 * Thrown when an administrator attempts to register a PIN code that already exists.
 */
public class DuplicatePincodeException extends RuntimeException {

    private final String pincode;

    public DuplicatePincodeException(String pincode) {
        super("PIN code " + pincode + " already exists.");
        this.pincode = pincode;
    }

    public String getPincode() {
        return pincode;
    }
}

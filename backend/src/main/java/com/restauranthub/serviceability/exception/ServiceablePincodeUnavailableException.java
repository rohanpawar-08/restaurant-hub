package com.restauranthub.serviceability.exception;

/**
 * Thrown when an order is attempted with a PIN code that is not configured or inactive.
 */
public class ServiceablePincodeUnavailableException extends RuntimeException {

    private final String pincode;

    public ServiceablePincodeUnavailableException(String pincode) {
        super("Delivery is not available for PIN code " + pincode + ".");
        this.pincode = pincode;
    }

    public String getPincode() {
        return pincode;
    }
}

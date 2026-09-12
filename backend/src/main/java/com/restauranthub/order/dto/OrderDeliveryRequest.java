package com.restauranthub.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Validated delivery and recipient contact snapshot payload for order creation.
 * Enforces strict India-first validation rules and normalizes blank strings to null.
 */
public record OrderDeliveryRequest(
        @NotBlank(message = "Recipient name is required")
        @Size(min = 2, max = 120, message = "Recipient name must be between 2 and 120 characters")
        String recipientName,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[6-9][0-9]{9}$", message = "Please enter a valid 10-digit Indian mobile number")
        String phone,

        @NotBlank(message = "Address line 1 is required")
        @Size(min = 5, max = 255, message = "Address line 1 must be between 5 and 255 characters")
        String addressLine1,

        @Size(max = 255, message = "Address line 2 must not exceed 255 characters")
        String addressLine2,

        @Size(max = 150, message = "Landmark must not exceed 150 characters")
        String landmark,

        @NotBlank(message = "City is required")
        @Size(min = 2, max = 100, message = "City must be between 2 and 100 characters")
        String city,

        @NotBlank(message = "State is required")
        @Size(min = 2, max = 100, message = "State must be between 2 and 100 characters")
        String state,

        @NotBlank(message = "PIN code is required")
        @Pattern(regexp = "^[0-9]{6}$", message = "Please enter a valid 6-digit PIN code")
        String pincode,

        @Size(max = 500, message = "Delivery instructions must not exceed 500 characters")
        String deliveryInstructions
) {
    public OrderDeliveryRequest {
        recipientName = recipientName != null ? recipientName.trim() : null;
        phone = phone != null ? phone.trim() : null;
        addressLine1 = addressLine1 != null ? addressLine1.trim() : null;
        addressLine2 = (addressLine2 != null && !addressLine2.isBlank()) ? addressLine2.trim() : null;
        landmark = (landmark != null && !landmark.isBlank()) ? landmark.trim() : null;
        city = city != null ? city.trim() : null;
        state = state != null ? state.trim() : null;
        pincode = pincode != null ? pincode.trim() : null;
        deliveryInstructions = (deliveryInstructions != null && !deliveryInstructions.isBlank()) ? deliveryInstructions.trim() : null;
    }
}

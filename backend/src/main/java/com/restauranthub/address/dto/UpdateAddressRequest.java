package com.restauranthub.address.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateAddressRequest(
        @NotBlank(message = "Address label is required (e.g. Home, Work, Other)")
        @Size(max = 50, message = "Label must not exceed 50 characters")
        String label,

        @NotBlank(message = "Recipient name is required")
        @Size(min = 2, max = 120, message = "Recipient name must be between 2 and 120 characters")
        String recipientName,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^(?:\\+91)?[6-9]\\d{9}$", message = "Phone must be a valid 10-digit Indian mobile number")
        String recipientPhone,

        @NotBlank(message = "Address Line 1 is required")
        @Size(min = 5, max = 255, message = "Address Line 1 must be between 5 and 255 characters")
        String addressLine1,

        @Size(max = 255, message = "Address Line 2 must not exceed 255 characters")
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
        @Pattern(regexp = "^\\d{6}$", message = "PIN code must be exactly 6 digits")
        String pincode,

        Boolean isDefault
) {
}

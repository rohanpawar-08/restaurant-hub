package com.restauranthub.serviceability.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Payload submitted by administrators to add a new serviceable PIN code.
 */
public record CreateServiceablePincodeRequest(
        @NotBlank(message = "PIN code is required")
        @Pattern(
                regexp = "^[1-9][0-9]{5}$",
                message = "PIN code must be a valid 6-digit Indian postal code"
        )
        String pincode,

        Boolean active
) {
}

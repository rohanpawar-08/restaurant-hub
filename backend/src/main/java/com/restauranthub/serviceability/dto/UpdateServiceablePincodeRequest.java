package com.restauranthub.serviceability.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Payload submitted by administrators to update a serviceable PIN code.
 */
public record UpdateServiceablePincodeRequest(
        @Pattern(
                regexp = "^[1-9][0-9]{5}$",
                message = "PIN code must be a valid 6-digit Indian postal code"
        )
        String pincode,

        @NotNull(message = "Active status is required")
        Boolean active
) {
}

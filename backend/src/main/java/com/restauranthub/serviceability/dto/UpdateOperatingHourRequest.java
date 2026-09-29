package com.restauranthub.serviceability.dto;

import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Payload submitted by administrators to update operating hours for a day of week.
 */
public record UpdateOperatingHourRequest(
        @NotNull(message = "Day of week is required")
        DayOfWeek dayOfWeek,

        LocalTime openTime,
        LocalTime closeTime,

        @NotNull(message = "Closed status is required")
        Boolean closed
) {
}

package com.restauranthub.serviceability.dto;

import com.restauranthub.serviceability.RestaurantOperatingHour;
import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Public and administrative representation of weekly operating hours for a specific day.
 */
public record OperatingHourResponse(
        Long id,
        DayOfWeek dayOfWeek,
        LocalTime openTime,
        LocalTime closeTime,
        Boolean closed
) {
    public static OperatingHourResponse fromEntity(RestaurantOperatingHour entity) {
        if (entity == null) {
            return null;
        }
        return new OperatingHourResponse(
                entity.getId(),
                entity.getDayOfWeek(),
                entity.getOpenTime(),
                entity.getCloseTime(),
                entity.getClosed()
        );
    }
}

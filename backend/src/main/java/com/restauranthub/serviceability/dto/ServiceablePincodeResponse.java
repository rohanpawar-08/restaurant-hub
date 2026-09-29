package com.restauranthub.serviceability.dto;

import com.restauranthub.serviceability.RestaurantServiceablePincode;
import java.time.LocalDateTime;

/**
 * Administrative and serviceability response representing a registered PIN code.
 */
public record ServiceablePincodeResponse(
        Long id,
        String pincode,
        Boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static ServiceablePincodeResponse fromEntity(RestaurantServiceablePincode entity) {
        if (entity == null) {
            return null;
        }
        return new ServiceablePincodeResponse(
                entity.getId(),
                entity.getPincode(),
                entity.getActive(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}

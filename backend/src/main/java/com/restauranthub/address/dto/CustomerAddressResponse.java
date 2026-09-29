package com.restauranthub.address.dto;

import com.restauranthub.address.CustomerAddress;
import java.time.LocalDateTime;

/**
 * Public response DTO for a saved customer address.
 */
public record CustomerAddressResponse(
        Long id,
        String label,
        String recipientName,
        String recipientPhone,
        String addressLine1,
        String addressLine2,
        String landmark,
        String city,
        String state,
        String pincode,
        Boolean isDefault,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static CustomerAddressResponse fromEntity(CustomerAddress entity) {
        if (entity == null) {
            return null;
        }
        return new CustomerAddressResponse(
                entity.getId(),
                entity.getLabel(),
                entity.getRecipientName(),
                entity.getRecipientPhone(),
                entity.getAddressLine1(),
                entity.getAddressLine2(),
                entity.getLandmark(),
                entity.getCity(),
                entity.getState(),
                entity.getPincode(),
                Boolean.TRUE.equals(entity.getIsDefault()),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}

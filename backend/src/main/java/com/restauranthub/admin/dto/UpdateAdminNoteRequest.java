package com.restauranthub.admin.dto;

import jakarta.validation.constraints.Size;

/**
 * Request DTO for updating internal operational note on an order.
 */
public record UpdateAdminNoteRequest(
        @Size(max = 1000, message = "Admin note cannot exceed 1000 characters.")
        String adminNote
) {
}

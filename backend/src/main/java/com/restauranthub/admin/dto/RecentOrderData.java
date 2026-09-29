package com.restauranthub.admin.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Compact recent order summary for dashboard display.
 */
public record RecentOrderData(
        Long id,
        String orderNumber,
        String recipientName,
        BigDecimal total,
        String status,
        LocalDateTime createdAt
) {
}

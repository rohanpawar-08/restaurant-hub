package com.restauranthub.admin.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Daily aggregated sales data for trend visualization.
 */
public record DailySalesData(
        LocalDate date,
        long deliveredOrderCount,
        BigDecimal revenue
) {
}

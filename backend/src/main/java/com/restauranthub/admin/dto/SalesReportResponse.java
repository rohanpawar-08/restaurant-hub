package com.restauranthub.admin.dto;

import java.math.BigDecimal;

/**
 * Sales report for a specified date range.
 * Revenue and average order value are derived exclusively from DELIVERED orders.
 */
public record SalesReportResponse(
        long totalOrders,
        long deliveredOrders,
        long cancelledOrders,
        BigDecimal revenue,
        BigDecimal averageOrderValue,
        BigDecimal cancellationRate,
        java.util.List<DailySalesData> dailyTrend,
        java.util.List<TopSellingItemData> topSellingItems
) {
}

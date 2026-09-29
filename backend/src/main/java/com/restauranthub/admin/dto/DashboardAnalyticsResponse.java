package com.restauranthub.admin.dto;

import java.math.BigDecimal;

/**
 * Enhanced admin dashboard summary with timezone-aware business-day metrics.
 * Revenue is calculated only from DELIVERED orders (realized revenue).
 */
public record DashboardAnalyticsResponse(
        // Today's metrics (business-day aware using restaurant timezone)
        long todayOrders,
        BigDecimal todayRevenue,
        long activeOrders,
        long todayDelivered,
        long todayCancelled,
        BigDecimal averageOrderValue,

        // Status breakdown (real order counts)
        long confirmedOrders,
        long preparingOrders,
        long readyOrders,
        long outForDeliveryOrders,
        long deliveredOrders,
        long cancelledOrders,

        // Inventory & users
        long totalCustomers,
        long totalFoods,
        long activeFoods
) {
}

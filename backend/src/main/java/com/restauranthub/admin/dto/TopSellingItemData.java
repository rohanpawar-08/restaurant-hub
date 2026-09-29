package com.restauranthub.admin.dto;

import java.math.BigDecimal;

/**
 * Aggregated top-selling item data using immutable order_items snapshot fields.
 * Uses food_name and unit_price from the order record, not the current Food entity,
 * ensuring accurate historical reporting even after menu changes.
 */
public record TopSellingItemData(
        String foodName,
        long quantitySold,
        BigDecimal revenue
) {
}

package com.restauranthub.order.dto;

import java.math.BigDecimal;

/**
 * Represents an item from a historical order that is currently available in the menu with current pricing.
 */
public record ReorderItemDto(
        Long foodId,
        String name,
        Integer quantity,
        BigDecimal currentPrice,
        Boolean available,
        String imageUrl,
        Boolean veg,
        String categoryName
) {
}

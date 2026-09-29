package com.restauranthub.order.dto;

/**
 * Represents an item from a historical order that is currently out of stock, inactive, or removed.
 */
public record ReorderUnavailableItemDto(
        Long foodId,
        String name,
        Integer quantity,
        String reason
) {
}

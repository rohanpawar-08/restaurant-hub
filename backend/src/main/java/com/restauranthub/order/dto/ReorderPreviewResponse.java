package com.restauranthub.order.dto;

import java.util.List;

/**
 * DTO containing the live catalog evaluation of a past order for customer reordering.
 */
public record ReorderPreviewResponse(
        Long orderId,
        String orderNumber,
        List<ReorderItemDto> items,
        List<ReorderUnavailableItemDto> unavailableItems,
        boolean canReorder
) {
}

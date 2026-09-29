package com.restauranthub.order;

import java.time.LocalDateTime;
import org.springframework.stereotype.Component;

/**
 * Authoritative domain state machine and lifecycle manager for Order states.
 * Centralizes all transition rules, cancellation eligibility, and operational timestamps.
 */
@Component
public class OrderStatusManager {

    private final java.time.Clock clock;

    public OrderStatusManager() {
        this(java.time.Clock.systemDefaultZone());
    }

    @org.springframework.beans.factory.annotation.Autowired
    public OrderStatusManager(java.time.Clock clock) {
        this.clock = clock != null ? clock : java.time.Clock.systemDefaultZone();
    }

    /**
     * Evaluates whether a transition from current status to next status is permitted.
     * Null current status represents initial order placement, which can only be CONFIRMED.
     */
    public boolean isValidTransition(OrderStatus current, OrderStatus next) {
        if (current == null) {
            return next == OrderStatus.CONFIRMED;
        }
        if (next == null || current == next) {
            return false;
        }

        return switch (current) {
            case CONFIRMED -> next == OrderStatus.PREPARING || next == OrderStatus.CANCELLED;
            case PREPARING -> next == OrderStatus.READY || next == OrderStatus.CANCELLED;
            case READY -> next == OrderStatus.OUT_FOR_DELIVERY;
            case OUT_FOR_DELIVERY -> next == OrderStatus.DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }

    /**
     * Customer may cancel only their own order and ONLY while in CONFIRMED status.
     * Cancellation is strictly prohibited once the kitchen has begun preparation.
     */
    public boolean canCustomerCancel(OrderStatus current) {
        return current == OrderStatus.CONFIRMED;
    }

    /**
     * Restaurant Administrator may cancel orders in either CONFIRMED or PREPARING status.
     */
    public boolean canAdminCancel(OrderStatus current) {
        return current == OrderStatus.CONFIRMED || current == OrderStatus.PREPARING;
    }

    /**
     * Sets the matching server-generated operational timestamp on the order for the target status.
     */
    public void recordStatusTimestamp(Order order, OrderStatus targetStatus) {
        if (order == null || targetStatus == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        switch (targetStatus) {
            case CONFIRMED -> {
                if (order.getConfirmedAt() == null) {
                    order.setConfirmedAt(now);
                }
            }
            case PREPARING -> order.setPreparingAt(now);
            case READY -> order.setReadyAt(now);
            case OUT_FOR_DELIVERY -> order.setOutForDeliveryAt(now);
            case DELIVERED -> order.setDeliveredAt(now);
            case CANCELLED -> order.setCancelledAt(now);
        }
    }

    /**
     * Alias for recordStatusTimestamp.
     */
    public void setTimestampForStatus(Order order, OrderStatus targetStatus) {
        recordStatusTimestamp(order, targetStatus);
    }
}

package com.restauranthub.order;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderStatusManagerTest {

    private OrderStatusManager manager;

    @BeforeEach
    void setUp() {
        manager = new OrderStatusManager();
    }

    @Test
    @DisplayName("Initial creation should transition from null to CONFIRMED")
    void shouldAllowInitialCreationToConfirmed() {
        assertTrue(manager.isValidTransition(null, OrderStatus.CONFIRMED));
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"PREPARING", "READY", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED"})
    @DisplayName("Initial creation should not allow skipping straight to other statuses")
    void shouldNotAllowInitialCreationToOtherStatuses(OrderStatus status) {
        assertFalse(manager.isValidTransition(null, status));
    }

    @Test
    @DisplayName("Valid forward lifecycle transitions")
    void shouldAllowForwardLifecycleTransitions() {
        assertTrue(manager.isValidTransition(OrderStatus.CONFIRMED, OrderStatus.PREPARING));
        assertTrue(manager.isValidTransition(OrderStatus.PREPARING, OrderStatus.READY));
        assertTrue(manager.isValidTransition(OrderStatus.READY, OrderStatus.OUT_FOR_DELIVERY));
        assertTrue(manager.isValidTransition(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERED));
    }

    @Test
    @DisplayName("Admin cancellation allowed states")
    void shouldAllowAdminCancellation() {
        assertTrue(manager.isValidTransition(OrderStatus.CONFIRMED, OrderStatus.CANCELLED));
        assertTrue(manager.isValidTransition(OrderStatus.PREPARING, OrderStatus.CANCELLED));
        assertTrue(manager.canAdminCancel(OrderStatus.CONFIRMED));
        assertTrue(manager.canAdminCancel(OrderStatus.PREPARING));

        assertFalse(manager.canAdminCancel(OrderStatus.READY));
        assertFalse(manager.canAdminCancel(OrderStatus.OUT_FOR_DELIVERY));
        assertFalse(manager.canAdminCancel(OrderStatus.DELIVERED));
        assertFalse(manager.canAdminCancel(OrderStatus.CANCELLED));
    }

    @Test
    @DisplayName("Customer cancellation allowed only for CONFIRMED")
    void shouldAllowCustomerCancellationOnlyWhenConfirmed() {
        assertTrue(manager.canCustomerCancel(OrderStatus.CONFIRMED));

        assertFalse(manager.canCustomerCancel(OrderStatus.PREPARING));
        assertFalse(manager.canCustomerCancel(OrderStatus.READY));
        assertFalse(manager.canCustomerCancel(OrderStatus.OUT_FOR_DELIVERY));
        assertFalse(manager.canCustomerCancel(OrderStatus.DELIVERED));
        assertFalse(manager.canCustomerCancel(OrderStatus.CANCELLED));
    }

    @Test
    @DisplayName("Terminal states DELIVERED and CANCELLED cannot transition anywhere")
    void terminalStatesCannotTransition() {
        for (OrderStatus target : OrderStatus.values()) {
            assertFalse(manager.isValidTransition(OrderStatus.DELIVERED, target));
            assertFalse(manager.isValidTransition(OrderStatus.CANCELLED, target));
        }
    }

    @Test
    @DisplayName("Setting status timestamp generates correct server timestamp")
    void shouldSetMatchingTimestampOnOrder() {
        Order order = new Order();

        manager.setTimestampForStatus(order, OrderStatus.CONFIRMED);
        assertNotNull(order.getConfirmedAt());
        assertNull(order.getPreparingAt());

        manager.setTimestampForStatus(order, OrderStatus.PREPARING);
        assertNotNull(order.getPreparingAt());
        assertNull(order.getReadyAt());

        manager.setTimestampForStatus(order, OrderStatus.READY);
        assertNotNull(order.getReadyAt());
        assertNull(order.getOutForDeliveryAt());

        manager.setTimestampForStatus(order, OrderStatus.OUT_FOR_DELIVERY);
        assertNotNull(order.getOutForDeliveryAt());
        assertNull(order.getDeliveredAt());

        manager.setTimestampForStatus(order, OrderStatus.DELIVERED);
        assertNotNull(order.getDeliveredAt());
        assertNull(order.getCancelledAt());

        manager.setTimestampForStatus(order, OrderStatus.CANCELLED);
        assertNotNull(order.getCancelledAt());
    }
}

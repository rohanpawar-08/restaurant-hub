package com.restauranthub.admin;

import com.restauranthub.order.Order;
import com.restauranthub.order.OrderRepository;
import com.restauranthub.order.OrderStatus;
import com.restauranthub.order.OrderStatusHistory;
import com.restauranthub.order.OrderStatusManager;
import com.restauranthub.order.dto.OrderResponse;
import com.restauranthub.order.dto.OrderStatusHistoryResponse;
import com.restauranthub.order.exception.InvalidOrderStatusTransitionException;
import com.restauranthub.order.exception.OrderNotFoundException;
import com.restauranthub.user.User;
import com.restauranthub.user.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enterprise Service governing administrative restaurant-wide order operations,
 * state machine transitions, operational queue sorting, and status history audit recording.
 */
@Service
public class AdminOrderService {

    private final OrderRepository orderRepository;
    private final OrderStatusManager orderStatusManager;
    private final UserRepository userRepository;

    public AdminOrderService(
            OrderRepository orderRepository,
            OrderStatusManager orderStatusManager,
            UserRepository userRepository
    ) {
        this.orderRepository = orderRepository;
        this.orderStatusManager = orderStatusManager;
        this.userRepository = userRepository;
    }

    /**
     * Retrieves all restaurant orders sorted newest first with administrative metadata.
     */
    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(OrderResponse::fromEntityForAdmin)
                .toList();
    }

    /**
     * Retrieves orders filtered by status with operational sorting:
     * - Active in-progress states (CONFIRMED, PREPARING, READY, OUT_FOR_DELIVERY) are sorted
     *   oldest first (FIFO) so kitchen/delivery staff do not miss older tickets.
     * - Terminal states (DELIVERED, CANCELLED) are sorted newest first.
     */
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByStatus(OrderStatus status) {
        if (status == null) {
            return getAllOrders();
        }

        List<Order> orders;
        if (status == OrderStatus.DELIVERED || status == OrderStatus.CANCELLED) {
            orders = orderRepository.findByStatusOrderByCreatedAtDesc(status);
        } else {
            orders = orderRepository.findByStatusOrderByCreatedAtAsc(status);
            if (orders == null || orders.isEmpty()) {
                orders = orderRepository.findByStatusOrderByCreatedAtDesc(status);
            }
        }

        return (orders != null ? orders : List.<Order>of()).stream()
                .map(OrderResponse::fromEntityForAdmin)
                .toList();
    }

    /**
     * Retrieves a single order by ID for administrator inspection.
     */
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {
        Order order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        return OrderResponse.fromEntityForAdmin(order);
    }

    /**
     * Updates an order's lifecycle status according to the restaurant state machine rules,
     * updates matching operational timestamps, records cancellation metadata if cancelled,
     * and inserts an immutable status audit history row in the same transaction.
     */
    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus newStatus, String reason, String adminEmail) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Target order status cannot be null.");
        }

        String trimmedReason = reason != null ? reason.trim() : null;
        if (newStatus == OrderStatus.CANCELLED) {
            if (trimmedReason == null || trimmedReason.length() < 3) {
                throw new IllegalArgumentException("Cancellation reason must be at least 3 characters.");
            }
            if (trimmedReason.length() > 500) {
                throw new IllegalArgumentException("Cancellation reason cannot exceed 500 characters.");
            }
        }

        Order order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        OrderStatus currentStatus = order.getStatus();

        if (!isValidTransition(currentStatus, newStatus)) {
            throw new InvalidOrderStatusTransitionException(currentStatus, newStatus);
        }

        if (newStatus == OrderStatus.CANCELLED) {
            if (!orderStatusManager.canAdminCancel(currentStatus)) {
                throw new InvalidOrderStatusTransitionException(currentStatus, newStatus);
            }
        }

        order.setStatus(newStatus);
        orderStatusManager.recordStatusTimestamp(order, newStatus);

        User adminUser = null;
        if (adminEmail != null && !adminEmail.isBlank()) {
            adminUser = userRepository.findByEmailIgnoreCase(adminEmail.trim().toLowerCase()).orElse(null);
        }

        if (newStatus == OrderStatus.CANCELLED) {
            order.setCancellationReason(trimmedReason);
            order.setCancelledAt(LocalDateTime.now());
            order.setCancelledByUser(adminUser);
            order.setCancelledByRole("ADMIN");
        }

        String note = (trimmedReason != null && !trimmedReason.isBlank())
                ? trimmedReason
                : ("Status updated to " + newStatus);

        OrderStatusHistory history = new OrderStatusHistory(
                order,
                currentStatus,
                newStatus,
                adminUser,
                "ADMIN",
                note
        );
        order.addStatusHistory(history);

        Order savedOrder = orderRepository.save(order);
        return OrderResponse.fromEntityForAdmin(savedOrder);
    }

    /**
     * Backward-compatible overload for status updates without explicit reason or principal.
     */
    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus newStatus) {
        String defaultReason = newStatus == OrderStatus.CANCELLED ? "Cancelled by restaurant administrator" : null;
        return updateOrderStatus(orderId, newStatus, defaultReason, null);
    }

    /**
     * Dedicated administrative cancellation method.
     */
    @Transactional
    public OrderResponse cancelOrder(Long orderId, String reason, String adminEmail) {
        return updateOrderStatus(orderId, OrderStatus.CANCELLED, reason, adminEmail);
    }

    /**
     * Updates the internal operational administrative note for an order.
     * Guaranteed to never be exposed in customer-facing APIs.
     */
    @Transactional
    public OrderResponse updateAdminNote(Long orderId, String note) {
        if (note != null && note.length() > 1000) {
            throw new IllegalArgumentException("Admin note cannot exceed 1000 characters.");
        }

        Order order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        order.setAdminNote(note != null ? note.trim() : null);
        Order savedOrder = orderRepository.save(order);
        return OrderResponse.fromEntityForAdmin(savedOrder);
    }

    /**
     * Retrieves the complete status audit trail for an order.
     */
    @Transactional(readOnly = true)
    public List<OrderStatusHistoryResponse> getOrderStatusHistory(Long orderId) {
        Order order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        return order.getStatusHistory().stream()
                .map(OrderStatusHistoryResponse::fromEntity)
                .toList();
    }

    /**
     * Evaluates whether a status transition is permitted by the domain state machine.
     */
    public boolean isValidTransition(OrderStatus current, OrderStatus next) {
        return orderStatusManager.isValidTransition(current, next);
    }
}

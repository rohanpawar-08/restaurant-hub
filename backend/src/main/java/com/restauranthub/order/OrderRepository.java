package com.restauranthub.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA Repository for Order entity operations.
 * Supports both customer ownership-isolated queries and restaurant-wide admin order queries.
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    /**
     * Retrieves all orders placed by a specific user, sorted newest first.
     * Eagerly fetches items to eliminate N+1 query overhead.
     */
    @EntityGraph(attributePaths = {"items", "items.food"})
    List<Order> findByUserIdOrderByCreatedAtDesc(Long userId);

    /**
     * Retrieves a single order by ID belonging specifically to the requested user.
     * Guarantees that customer A cannot access customer B's order by ID.
     */
    @EntityGraph(attributePaths = {"items", "items.food"})
    Optional<Order> findByIdAndUserId(Long id, Long userId);

    /**
     * Admin query: Retrieves all orders restaurant-wide, sorted newest first.
     */
    @EntityGraph(attributePaths = {"items", "items.food"})
    List<Order> findAllByOrderByCreatedAtDesc();

    /**
     * Admin query: Retrieves orders by lifecycle status, sorted newest first.
     */
    @EntityGraph(attributePaths = {"items", "items.food"})
    List<Order> findByStatusOrderByCreatedAtDesc(OrderStatus status);

    /**
     * Operational query: Retrieves orders by lifecycle status, sorted oldest first (FIFO kitchen queue).
     */
    @EntityGraph(attributePaths = {"items", "items.food"})
    List<Order> findByStatusOrderByCreatedAtAsc(OrderStatus status);

    /**
     * Operational query: Retrieves orders matching any of the active statuses, sorted oldest first.
     */
    @EntityGraph(attributePaths = {"items", "items.food"})
    List<Order> findByStatusInOrderByCreatedAtAsc(Collection<OrderStatus> statuses);

    /**
     * Admin query: Retrieves a single order by ID with eagerly loaded items.
     */
    @EntityGraph(attributePaths = {"items", "items.food"})
    Optional<Order> findWithItemsById(Long id);

    /**
     * Metrics query: Counts orders matching a specific status efficiently.
     */
    long countByStatus(OrderStatus status);

    /**
     * Retrieves an order by its unique human-readable order number.
     */
    @EntityGraph(attributePaths = {"items", "items.food"})
    Optional<Order> findByOrderNumber(String orderNumber);

    /**
     * Checks if an order with the given order number exists.
     */
    boolean existsByOrderNumber(String orderNumber);

    // =========================================================================
    // Analytics / Reporting Queries (database-level aggregation)
    // =========================================================================

    /**
     * Counts orders within a date range.
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.createdAt >= :from AND o.createdAt < :to")
    long countByCreatedAtBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /**
     * Counts orders with a specific status within a date range.
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.status = :status AND o.createdAt >= :from AND o.createdAt < :to")
    long countByStatusAndCreatedAtBetween(@Param("status") OrderStatus status,
                                          @Param("from") LocalDateTime from,
                                          @Param("to") LocalDateTime to);

    /**
     * Sums total revenue from orders with a specific status within a date range.
     * Returns null if no matching orders exist.
     */
    @Query("SELECT COALESCE(SUM(o.total), 0) FROM Order o WHERE o.status = :status AND o.createdAt >= :from AND o.createdAt < :to")
    BigDecimal sumTotalByStatusAndCreatedAtBetween(@Param("status") OrderStatus status,
                                                    @Param("from") LocalDateTime from,
                                                    @Param("to") LocalDateTime to);

    /**
     * Counts orders with active (non-terminal) statuses.
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.status IN :statuses")
    long countByStatusIn(@Param("statuses") Collection<OrderStatus> statuses);

    /**
     * Retrieves the most recent orders (compact projection), sorted newest first.
     */
    @Query("SELECT o FROM Order o ORDER BY o.createdAt DESC")
    List<Order> findRecentOrders(Pageable pageable);

    /**
     * Daily delivered order count and revenue aggregation for sales trend.
     * Returns Object[] rows: [java.sql.Date, Long count, BigDecimal revenue]
     */
    @Query(value = "SELECT DATE(o.created_at) as order_date, COUNT(o.id) as order_count, COALESCE(SUM(o.total), 0) as revenue " +
            "FROM orders o WHERE o.status = 'DELIVERED' AND o.created_at >= :from AND o.created_at < :to " +
            "GROUP BY DATE(o.created_at) ORDER BY order_date ASC", nativeQuery = true)
    List<Object[]> findDailyDeliveredTrend(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /**
     * Top-selling items aggregation from DELIVERED orders using immutable snapshot fields.
     * Returns Object[] rows: [String foodName, Long totalQuantity, BigDecimal totalRevenue]
     */
    @Query(value = "SELECT oi.food_name, SUM(oi.quantity) as total_qty, SUM(oi.line_total) as total_rev " +
            "FROM order_items oi JOIN orders o ON oi.order_id = o.id " +
            "WHERE o.status = 'DELIVERED' AND o.created_at >= :from AND o.created_at < :to " +
            "GROUP BY oi.food_name ORDER BY total_qty DESC LIMIT :topN", nativeQuery = true)
    List<Object[]> findTopSellingItems(@Param("from") LocalDateTime from,
                                       @Param("to") LocalDateTime to,
                                       @Param("topN") int topN);
}


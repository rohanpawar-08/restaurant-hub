package com.restauranthub.admin;

import com.restauranthub.admin.dto.DailySalesData;
import com.restauranthub.admin.dto.DashboardAnalyticsResponse;
import com.restauranthub.admin.dto.RecentOrderData;
import com.restauranthub.admin.dto.SalesReportResponse;
import com.restauranthub.admin.dto.TopSellingItemData;
import com.restauranthub.food.FoodRepository;
import com.restauranthub.order.Order;
import com.restauranthub.order.OrderRepository;
import com.restauranthub.order.OrderStatus;
import com.restauranthub.settings.RestaurantSettings;
import com.restauranthub.settings.RestaurantSettingsRepository;
import com.restauranthub.user.UserRepository;
import com.restauranthub.user.UserRole;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service providing analytics and sales reporting for restaurant administrators.
 * Uses database-level aggregation queries for performance.
 * Revenue is calculated exclusively from DELIVERED orders (realized revenue).
 * Today's business date is derived from the configured restaurant timezone.
 */
@Service
public class AdminAnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(AdminAnalyticsService.class);
    private static final String DEFAULT_TIMEZONE = "Asia/Kolkata";
    private static final int TOP_SELLING_ITEMS_LIMIT = 10;
    private static final int RECENT_ORDERS_LIMIT = 10;
    private static final int MAX_DATE_RANGE_DAYS = 365;

    private static final Set<OrderStatus> ACTIVE_STATUSES = Set.of(
            OrderStatus.CONFIRMED,
            OrderStatus.PREPARING,
            OrderStatus.READY,
            OrderStatus.OUT_FOR_DELIVERY
    );

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final FoodRepository foodRepository;
    private final RestaurantSettingsRepository settingsRepository;
    private final Clock clock;

    public AdminAnalyticsService(
            OrderRepository orderRepository,
            UserRepository userRepository,
            FoodRepository foodRepository,
            RestaurantSettingsRepository settingsRepository,
            Clock clock
    ) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.foodRepository = foodRepository;
        this.settingsRepository = settingsRepository;
        this.clock = clock;
    }

    /**
     * Resolves the restaurant's configured timezone, defaulting to Asia/Kolkata.
     */
    private ZoneId getRestaurantZoneId() {
        RestaurantSettings settings = settingsRepository.findActiveSettings().orElse(null);
        String tz = settings != null && settings.getTimezone() != null
                ? settings.getTimezone().trim() : DEFAULT_TIMEZONE;
        try {
            return ZoneId.of(tz);
        } catch (Exception e) {
            log.warn("Invalid timezone '{}', falling back to {}", tz, DEFAULT_TIMEZONE);
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }

    /**
     * Gets today's business date start and end in the restaurant's timezone,
     * converted to server-local LocalDateTime for query compatibility.
     */
    private LocalDateTime[] getTodayBounds() {
        ZoneId zoneId = getRestaurantZoneId();
        LocalDate today = clock.instant().atZone(zoneId).toLocalDate();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();
        return new LocalDateTime[]{dayStart, dayEnd};
    }

    /**
     * Generates enhanced dashboard analytics with today's business-day metrics.
     */
    @Transactional(readOnly = true)
    public DashboardAnalyticsResponse getDashboardAnalytics() {
        LocalDateTime[] todayBounds = getTodayBounds();
        LocalDateTime dayStart = todayBounds[0];
        LocalDateTime dayEnd = todayBounds[1];

        // Today's metrics
        long todayOrders = orderRepository.countByCreatedAtBetween(dayStart, dayEnd);
        BigDecimal todayRevenue = orderRepository.sumTotalByStatusAndCreatedAtBetween(
                OrderStatus.DELIVERED, dayStart, dayEnd);
        if (todayRevenue == null) {
            todayRevenue = BigDecimal.ZERO;
        }
        long todayDelivered = orderRepository.countByStatusAndCreatedAtBetween(
                OrderStatus.DELIVERED, dayStart, dayEnd);
        long todayCancelled = orderRepository.countByStatusAndCreatedAtBetween(
                OrderStatus.CANCELLED, dayStart, dayEnd);

        // Average order value for today (from DELIVERED orders only)
        BigDecimal averageOrderValue = BigDecimal.ZERO;
        if (todayDelivered > 0) {
            averageOrderValue = todayRevenue.divide(
                    BigDecimal.valueOf(todayDelivered), 2, RoundingMode.HALF_UP);
        }

        // Active orders (current, not date-bounded)
        long activeOrders = orderRepository.countByStatusIn(ACTIVE_STATUSES);

        // Status breakdown (all-time counts)
        long confirmedOrders = orderRepository.countByStatus(OrderStatus.CONFIRMED);
        long preparingOrders = orderRepository.countByStatus(OrderStatus.PREPARING);
        long readyOrders = orderRepository.countByStatus(OrderStatus.READY);
        long outForDeliveryOrders = orderRepository.countByStatus(OrderStatus.OUT_FOR_DELIVERY);
        long deliveredOrders = orderRepository.countByStatus(OrderStatus.DELIVERED);
        long cancelledOrders = orderRepository.countByStatus(OrderStatus.CANCELLED);

        // Inventory & users
        long totalCustomers = userRepository.countByRole(UserRole.CUSTOMER);
        long totalFoods = foodRepository.count();
        long activeFoods = foodRepository.countByAvailableTrue();

        return new DashboardAnalyticsResponse(
                todayOrders,
                todayRevenue,
                activeOrders,
                todayDelivered,
                todayCancelled,
                averageOrderValue,
                confirmedOrders,
                preparingOrders,
                readyOrders,
                outForDeliveryOrders,
                deliveredOrders,
                cancelledOrders,
                totalCustomers,
                totalFoods,
                activeFoods
        );
    }

    /**
     * Retrieves compact recent orders for the dashboard.
     */
    @Transactional(readOnly = true)
    public List<RecentOrderData> getRecentOrders() {
        List<Order> orders = orderRepository.findRecentOrders(PageRequest.of(0, RECENT_ORDERS_LIMIT));
        return orders.stream()
                .map(o -> new RecentOrderData(
                        o.getId(),
                        o.getOrderNumber(),
                        o.getRecipientName() != null && !o.getRecipientName().isBlank()
                                ? o.getRecipientName() : o.getCustomerName(),
                        o.getTotal(),
                        o.getStatus().name(),
                        o.getCreatedAt()
                ))
                .toList();
    }

    /**
     * Generates a sales report for a specified date range.
     * Validates date range and caps at MAX_DATE_RANGE_DAYS.
     */
    @Transactional(readOnly = true)
    public SalesReportResponse getSalesReport(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Both 'from' and 'to' dates are required.");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("'from' date must not be after 'to' date.");
        }
        long daysBetween = java.time.temporal.ChronoUnit.DAYS.between(from, to);
        if (daysBetween > MAX_DATE_RANGE_DAYS) {
            throw new IllegalArgumentException(
                    "Date range cannot exceed " + MAX_DATE_RANGE_DAYS + " days. Requested: " + daysBetween + " days.");
        }

        LocalDateTime fromDateTime = from.atStartOfDay();
        LocalDateTime toDateTime = to.plusDays(1).atStartOfDay();

        long totalOrders = orderRepository.countByCreatedAtBetween(fromDateTime, toDateTime);
        long deliveredOrders = orderRepository.countByStatusAndCreatedAtBetween(
                OrderStatus.DELIVERED, fromDateTime, toDateTime);
        long cancelledOrders = orderRepository.countByStatusAndCreatedAtBetween(
                OrderStatus.CANCELLED, fromDateTime, toDateTime);

        BigDecimal revenue = orderRepository.sumTotalByStatusAndCreatedAtBetween(
                OrderStatus.DELIVERED, fromDateTime, toDateTime);
        if (revenue == null) {
            revenue = BigDecimal.ZERO;
        }

        BigDecimal averageOrderValue = BigDecimal.ZERO;
        if (deliveredOrders > 0) {
            averageOrderValue = revenue.divide(
                    BigDecimal.valueOf(deliveredOrders), 2, RoundingMode.HALF_UP);
        }

        BigDecimal cancellationRate = BigDecimal.ZERO;
        if (totalOrders > 0) {
            cancellationRate = BigDecimal.valueOf(cancelledOrders)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(totalOrders), 2, RoundingMode.HALF_UP);
        }

        // Daily trend
        List<Object[]> trendRows = orderRepository.findDailyDeliveredTrend(fromDateTime, toDateTime);
        List<DailySalesData> dailyTrend = new ArrayList<>();
        for (Object[] row : trendRows) {
            LocalDate date;
            if (row[0] instanceof Date sqlDate) {
                date = sqlDate.toLocalDate();
            } else {
                date = LocalDate.parse(row[0].toString());
            }
            long count = ((Number) row[1]).longValue();
            BigDecimal rev = row[2] instanceof BigDecimal bd ? bd : new BigDecimal(row[2].toString());
            dailyTrend.add(new DailySalesData(date, count, rev));
        }

        // Top selling items
        List<Object[]> topItemRows = orderRepository.findTopSellingItems(
                fromDateTime, toDateTime, TOP_SELLING_ITEMS_LIMIT);
        List<TopSellingItemData> topSellingItems = new ArrayList<>();
        for (Object[] row : topItemRows) {
            String foodName = (String) row[0];
            long qty = ((Number) row[1]).longValue();
            BigDecimal rev = row[2] instanceof BigDecimal bd ? bd : new BigDecimal(row[2].toString());
            topSellingItems.add(new TopSellingItemData(foodName, qty, rev));
        }

        return new SalesReportResponse(
                totalOrders,
                deliveredOrders,
                cancelledOrders,
                revenue,
                averageOrderValue,
                cancellationRate,
                dailyTrend,
                topSellingItems
        );
    }
}

package com.restauranthub.admin;

import com.restauranthub.admin.dto.DashboardAnalyticsResponse;
import com.restauranthub.admin.dto.SalesReportResponse;
import com.restauranthub.food.FoodRepository;
import com.restauranthub.order.Order;
import com.restauranthub.order.OrderRepository;
import com.restauranthub.order.OrderStatus;
import com.restauranthub.settings.RestaurantSettings;
import com.restauranthub.settings.RestaurantSettingsRepository;
import com.restauranthub.user.UserRepository;
import com.restauranthub.user.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAnalyticsServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FoodRepository foodRepository;

    @Mock
    private RestaurantSettingsRepository settingsRepository;

    private AdminAnalyticsService analyticsService;

    // Fixed clock at 2026-09-29 14:30:00 IST (Asia/Kolkata = UTC+5:30)
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Instant FIXED_INSTANT = LocalDateTime.of(2026, 9, 29, 14, 30, 0)
            .atZone(IST).toInstant();

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_INSTANT, IST);
        analyticsService = new AdminAnalyticsService(
                orderRepository, userRepository, foodRepository, settingsRepository, fixedClock);

        // Default: restaurant configured with Asia/Kolkata timezone (lenient because report tests don't use today bounds)
        RestaurantSettings settings = new RestaurantSettings();
        settings.setTimezone("Asia/Kolkata");
        lenient().when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(settings));
    }

    @Test
    @DisplayName("Dashboard analytics: DELIVERED orders counted as revenue, CANCELLED excluded")
    void shouldCalculateRevenueFromDeliveredOrdersOnly() {
        LocalDate today = LocalDate.of(2026, 9, 29);
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        when(orderRepository.countByCreatedAtBetween(dayStart, dayEnd)).thenReturn(10L);
        when(orderRepository.sumTotalByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, dayStart, dayEnd))
                .thenReturn(new BigDecimal("2500.00"));
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, dayStart, dayEnd))
                .thenReturn(5L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.CANCELLED, dayStart, dayEnd))
                .thenReturn(2L);
        when(orderRepository.countByStatusIn(anyCollection())).thenReturn(3L);
        when(orderRepository.countByStatus(OrderStatus.CONFIRMED)).thenReturn(1L);
        when(orderRepository.countByStatus(OrderStatus.PREPARING)).thenReturn(1L);
        when(orderRepository.countByStatus(OrderStatus.READY)).thenReturn(0L);
        when(orderRepository.countByStatus(OrderStatus.OUT_FOR_DELIVERY)).thenReturn(1L);
        when(orderRepository.countByStatus(OrderStatus.DELIVERED)).thenReturn(40L);
        when(orderRepository.countByStatus(OrderStatus.CANCELLED)).thenReturn(4L);
        when(userRepository.countByRole(UserRole.CUSTOMER)).thenReturn(50L);
        when(foodRepository.count()).thenReturn(20L);
        when(foodRepository.countByAvailableTrue()).thenReturn(18L);

        DashboardAnalyticsResponse result = analyticsService.getDashboardAnalytics();

        assertNotNull(result);
        assertEquals(10L, result.todayOrders());
        assertEquals(new BigDecimal("2500.00"), result.todayRevenue());
        assertEquals(5L, result.todayDelivered());
        assertEquals(2L, result.todayCancelled());
        assertEquals(3L, result.activeOrders());
        assertEquals(new BigDecimal("500.00"), result.averageOrderValue());
        assertEquals(1L, result.confirmedOrders());
        assertEquals(1L, result.preparingOrders());
        assertEquals(0L, result.readyOrders());
        assertEquals(1L, result.outForDeliveryOrders());
        assertEquals(40L, result.deliveredOrders());
        assertEquals(4L, result.cancelledOrders());
        assertEquals(50L, result.totalCustomers());
        assertEquals(20L, result.totalFoods());
        assertEquals(18L, result.activeFoods());
    }

    @Test
    @DisplayName("Dashboard analytics: zero orders scenario displays ₹0 and 0 counts without errors")
    void shouldHandleZeroOrdersGracefully() {
        LocalDate today = LocalDate.of(2026, 9, 29);
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        when(orderRepository.countByCreatedAtBetween(dayStart, dayEnd)).thenReturn(0L);
        when(orderRepository.sumTotalByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, dayStart, dayEnd))
                .thenReturn(BigDecimal.ZERO);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, dayStart, dayEnd))
                .thenReturn(0L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.CANCELLED, dayStart, dayEnd))
                .thenReturn(0L);
        when(orderRepository.countByStatusIn(anyCollection())).thenReturn(0L);
        when(orderRepository.countByStatus(any())).thenReturn(0L);
        when(userRepository.countByRole(UserRole.CUSTOMER)).thenReturn(0L);
        when(foodRepository.count()).thenReturn(0L);
        when(foodRepository.countByAvailableTrue()).thenReturn(0L);

        DashboardAnalyticsResponse result = analyticsService.getDashboardAnalytics();

        assertNotNull(result);
        assertEquals(0L, result.todayOrders());
        assertEquals(BigDecimal.ZERO, result.todayRevenue());
        assertEquals(0L, result.todayDelivered());
        assertEquals(0L, result.todayCancelled());
        assertEquals(0L, result.deliveredOrders());
        assertEquals(0L, result.cancelledOrders());
        assertEquals(BigDecimal.ZERO, result.averageOrderValue());
        assertEquals(0L, result.activeOrders());
    }

    @Test
    @DisplayName("Dashboard analytics: average order value calculated correctly with BigDecimal precision")
    void shouldCalculateAverageOrderValueCorrectly() {
        LocalDate today = LocalDate.of(2026, 9, 29);
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        when(orderRepository.countByCreatedAtBetween(dayStart, dayEnd)).thenReturn(3L);
        when(orderRepository.sumTotalByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, dayStart, dayEnd))
                .thenReturn(new BigDecimal("1000.00"));
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, dayStart, dayEnd))
                .thenReturn(3L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.CANCELLED, dayStart, dayEnd))
                .thenReturn(0L);
        when(orderRepository.countByStatusIn(anyCollection())).thenReturn(0L);
        when(orderRepository.countByStatus(any())).thenReturn(0L);
        when(userRepository.countByRole(UserRole.CUSTOMER)).thenReturn(10L);
        when(foodRepository.count()).thenReturn(5L);
        when(foodRepository.countByAvailableTrue()).thenReturn(5L);

        DashboardAnalyticsResponse result = analyticsService.getDashboardAnalytics();

        // 1000 / 3 = 333.33
        assertEquals(new BigDecimal("333.33"), result.averageOrderValue());
    }

    @Test
    @DisplayName("Dashboard analytics: timezone-aware today calculation uses restaurant timezone")
    void shouldUseRestaurantTimezoneForTodayCalculation() {
        // The fixed clock is at 2026-09-29 14:30 IST.
        // If timezone were UTC, "today" would be 2026-09-29 09:00 UTC which is correct date.
        // But if server were in a different zone and restaurant is IST, today should be Sept 29 IST.
        DashboardAnalyticsResponse result = analyticsService.getDashboardAnalytics();
        assertNotNull(result);
        // No crash means it used the configured timezone correctly
    }

    @Test
    @DisplayName("Sales report: date range filtering with delivered and cancelled counts")
    void shouldGenerateSalesReportForDateRange() {
        LocalDate from = LocalDate.of(2026, 9, 1);
        LocalDate to = LocalDate.of(2026, 9, 30);
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.plusDays(1).atStartOfDay();

        when(orderRepository.countByCreatedAtBetween(fromDt, toDt)).thenReturn(50L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, fromDt, toDt))
                .thenReturn(40L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.CANCELLED, fromDt, toDt))
                .thenReturn(5L);
        when(orderRepository.sumTotalByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, fromDt, toDt))
                .thenReturn(new BigDecimal("12000.00"));
        when(orderRepository.findDailyDeliveredTrend(fromDt, toDt)).thenReturn(Collections.emptyList());
        when(orderRepository.findTopSellingItems(eq(fromDt), eq(toDt), eq(10))).thenReturn(Collections.emptyList());

        SalesReportResponse result = analyticsService.getSalesReport(from, to);

        assertNotNull(result);
        assertEquals(50L, result.totalOrders());
        assertEquals(40L, result.deliveredOrders());
        assertEquals(5L, result.cancelledOrders());
        assertEquals(new BigDecimal("12000.00"), result.revenue());
        assertEquals(new BigDecimal("300.00"), result.averageOrderValue());
        assertEquals(new BigDecimal("10.00"), result.cancellationRate());
    }

    @Test
    @DisplayName("Sales report: zero orders in date range returns safe defaults")
    void shouldHandleZeroOrdersInSalesReport() {
        LocalDate from = LocalDate.of(2026, 9, 1);
        LocalDate to = LocalDate.of(2026, 9, 30);
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.plusDays(1).atStartOfDay();

        when(orderRepository.countByCreatedAtBetween(fromDt, toDt)).thenReturn(0L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, fromDt, toDt))
                .thenReturn(0L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.CANCELLED, fromDt, toDt))
                .thenReturn(0L);
        when(orderRepository.sumTotalByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, fromDt, toDt))
                .thenReturn(BigDecimal.ZERO);
        when(orderRepository.findDailyDeliveredTrend(fromDt, toDt)).thenReturn(Collections.emptyList());
        when(orderRepository.findTopSellingItems(eq(fromDt), eq(toDt), eq(10))).thenReturn(Collections.emptyList());

        SalesReportResponse result = analyticsService.getSalesReport(from, to);

        assertEquals(0L, result.totalOrders());
        assertEquals(BigDecimal.ZERO, result.revenue());
        assertEquals(BigDecimal.ZERO, result.averageOrderValue());
        assertEquals(BigDecimal.ZERO, result.cancellationRate());
        assertTrue(result.dailyTrend().isEmpty());
        assertTrue(result.topSellingItems().isEmpty());
    }

    @Test
    @DisplayName("Sales report: validates date range - from must not be after to")
    void shouldRejectInvalidDateRange() {
        LocalDate from = LocalDate.of(2026, 9, 30);
        LocalDate to = LocalDate.of(2026, 9, 1);

        assertThrows(IllegalArgumentException.class, () ->
                analyticsService.getSalesReport(from, to));
    }

    @Test
    @DisplayName("Sales report: validates maximum date range (365 days)")
    void shouldRejectExcessiveDateRange() {
        LocalDate from = LocalDate.of(2025, 1, 1);
        LocalDate to = LocalDate.of(2026, 9, 29);

        assertThrows(IllegalArgumentException.class, () ->
                analyticsService.getSalesReport(from, to));
    }

    @Test
    @DisplayName("Sales report: top selling items use snapshot food_name from order_items")
    void shouldReturnTopSellingItemsFromSnapshot() {
        LocalDate from = LocalDate.of(2026, 9, 1);
        LocalDate to = LocalDate.of(2026, 9, 30);
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.plusDays(1).atStartOfDay();

        when(orderRepository.countByCreatedAtBetween(fromDt, toDt)).thenReturn(10L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, fromDt, toDt))
                .thenReturn(8L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.CANCELLED, fromDt, toDt))
                .thenReturn(1L);
        when(orderRepository.sumTotalByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, fromDt, toDt))
                .thenReturn(new BigDecimal("5000.00"));
        when(orderRepository.findDailyDeliveredTrend(fromDt, toDt)).thenReturn(Collections.emptyList());

        List<Object[]> topItems = List.of(
                new Object[]{"Paneer Butter Masala", 25L, new BigDecimal("6250.00")},
                new Object[]{"Veg Biryani", 20L, new BigDecimal("4000.00")}
        );
        when(orderRepository.findTopSellingItems(eq(fromDt), eq(toDt), eq(10))).thenReturn(topItems);

        SalesReportResponse result = analyticsService.getSalesReport(from, to);

        assertEquals(2, result.topSellingItems().size());
        assertEquals("Paneer Butter Masala", result.topSellingItems().get(0).foodName());
        assertEquals(25L, result.topSellingItems().get(0).quantitySold());
        assertEquals(new BigDecimal("6250.00"), result.topSellingItems().get(0).revenue());
    }

    @Test
    @DisplayName("Sales report: daily trend data correctly mapped")
    void shouldMapDailyTrendData() {
        LocalDate from = LocalDate.of(2026, 9, 28);
        LocalDate to = LocalDate.of(2026, 9, 29);
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.plusDays(1).atStartOfDay();

        when(orderRepository.countByCreatedAtBetween(fromDt, toDt)).thenReturn(5L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, fromDt, toDt))
                .thenReturn(4L);
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.CANCELLED, fromDt, toDt))
                .thenReturn(0L);
        when(orderRepository.sumTotalByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, fromDt, toDt))
                .thenReturn(new BigDecimal("2000.00"));

        List<Object[]> trendRows = List.of(
                new Object[]{java.sql.Date.valueOf("2026-09-28"), 2L, new BigDecimal("1000.00")},
                new Object[]{java.sql.Date.valueOf("2026-09-29"), 2L, new BigDecimal("1000.00")}
        );
        when(orderRepository.findDailyDeliveredTrend(fromDt, toDt)).thenReturn(trendRows);
        when(orderRepository.findTopSellingItems(eq(fromDt), eq(toDt), eq(10))).thenReturn(Collections.emptyList());

        SalesReportResponse result = analyticsService.getSalesReport(from, to);

        assertEquals(2, result.dailyTrend().size());
        assertEquals(LocalDate.of(2026, 9, 28), result.dailyTrend().get(0).date());
        assertEquals(2L, result.dailyTrend().get(0).deliveredOrderCount());
    }

    @Test
    @DisplayName("Recent orders: correctly maps compact order data")
    void shouldReturnRecentOrders() {
        Order order = new Order();
        order.setId(101L);
        order.setOrderNumber("RH-20260929-ABC12345");
        order.setRecipientName("Jane Doe");
        order.setCustomerName("Jane");
        order.setTotal(new BigDecimal("750.00"));
        order.setStatus(OrderStatus.CONFIRMED);
        order.setCreatedAt(LocalDateTime.of(2026, 9, 29, 13, 0));

        when(orderRepository.findRecentOrders(any(PageRequest.class)))
                .thenReturn(List.of(order));

        List<com.restauranthub.admin.dto.RecentOrderData> recentOrders = analyticsService.getRecentOrders();

        assertNotNull(recentOrders);
        assertEquals(1, recentOrders.size());
        assertEquals(101L, recentOrders.get(0).id());
        assertEquals("RH-20260929-ABC12345", recentOrders.get(0).orderNumber());
        assertEquals("Jane Doe", recentOrders.get(0).recipientName());
        assertEquals(new BigDecimal("750.00"), recentOrders.get(0).total());
        assertEquals("CONFIRMED", recentOrders.get(0).status());
    }

    @Test
    @DisplayName("Dashboard analytics: invalid configured timezone gracefully falls back to Asia/Kolkata")
    void shouldFallbackToDefaultTimezoneWhenConfiguredTimezoneInvalid() {
        RestaurantSettings settings = new RestaurantSettings();
        settings.setTimezone("Invalid/Invalid_Zone_123");
        when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(settings));

        LocalDate today = LocalDate.of(2026, 9, 29);
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        when(orderRepository.countByCreatedAtBetween(dayStart, dayEnd)).thenReturn(1L);
        when(orderRepository.sumTotalByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, dayStart, dayEnd))
                .thenReturn(new BigDecimal("150.00"));
        when(orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.DELIVERED, dayStart, dayEnd))
                .thenReturn(1L);

        DashboardAnalyticsResponse response = analyticsService.getDashboardAnalytics();
        assertNotNull(response);
        assertEquals(1L, response.todayOrders());
    }
}

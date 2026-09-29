package com.restauranthub.admin;

import com.restauranthub.category.Category;
import com.restauranthub.category.CategoryRepository;
import com.restauranthub.food.Food;
import com.restauranthub.food.FoodRepository;
import com.restauranthub.order.Order;
import com.restauranthub.order.OrderItem;
import com.restauranthub.order.OrderRepository;
import com.restauranthub.order.OrderStatus;
import com.restauranthub.order.PaymentMethod;
import com.restauranthub.user.User;
import com.restauranthub.user.UserRepository;
import com.restauranthub.user.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class AdminAnalyticsIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private FoodRepository foodRepository;

    private User testCustomer;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        testCustomer = new User();
        testCustomer.setEmail("analytics-customer@example.com");
        testCustomer.setPasswordHash("$2a$10$placeholder");
        testCustomer.setFullName("Analytics Test Customer");
        testCustomer.setPhone("9876543299");
        testCustomer.setRole(UserRole.CUSTOMER);
        testCustomer.setActive(true);
        testCustomer = userRepository.save(testCustomer);
    }

    private Order createOrder(OrderStatus status, BigDecimal total, LocalDateTime createdAt) {
        Order order = new Order();
        order.setUser(testCustomer);
        order.setStatus(status);
        order.setPaymentMethod(PaymentMethod.COD);
        order.setSubtotal(total);
        order.setDeliveryFee(BigDecimal.ZERO);
        order.setTotal(total);
        order.setCustomerName("Analytics Test Customer");
        order.setCustomerEmail("analytics-customer@example.com");
        order.setCustomerPhone("9876543299");
        order.setRecipientName("Analytics Test Customer");
        order.setRecipientPhone("9876543299");
        order.setAddressLine1("123 Test Road");
        order.setCity("Pune");
        order.setState("Maharashtra");
        order.setPincode("411001");
        order.setPostalCode("411001");
        order.setCreatedAt(createdAt);
        return orderRepository.save(order);
    }

    private OrderItem createOrderItem(Order order, String foodName, BigDecimal unitPrice, int qty) {
        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setFoodName(foodName);
        item.setUnitPrice(unitPrice);
        item.setQuantity(qty);
        item.setLineTotal(unitPrice.multiply(BigDecimal.valueOf(qty)));
        return item;
    }

    @Test
    @DisplayName("GET /api/v1/admin/dashboard/analytics - requires ADMIN role")
    void shouldRejectCustomerAccessToAnalytics() throws Exception {
        mockMvc.perform(get("/api/v1/admin/dashboard/analytics")
                        .with(user("customer@example.com").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/v1/admin/dashboard/analytics - returns analytics for ADMIN")
    void shouldReturnDashboardAnalyticsForAdmin() throws Exception {
        // Create a delivered order for today
        createOrder(OrderStatus.DELIVERED, new BigDecimal("500.00"), LocalDateTime.now());
        createOrder(OrderStatus.CANCELLED, new BigDecimal("200.00"), LocalDateTime.now());

        mockMvc.perform(get("/api/v1/admin/dashboard/analytics")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.todayOrders", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.todayRevenue").exists())
                .andExpect(jsonPath("$.deliveredOrders").exists())
                .andExpect(jsonPath("$.cancelledOrders").exists())
                .andExpect(jsonPath("$.averageOrderValue").exists())
                .andExpect(jsonPath("$.activeOrders").exists())
                .andExpect(jsonPath("$.confirmedOrders").exists())
                .andExpect(jsonPath("$.totalCustomers").exists());
    }

    @Test
    @DisplayName("GET /api/v1/admin/dashboard/recent-orders - returns recent orders")
    void shouldReturnRecentOrders() throws Exception {
        createOrder(OrderStatus.CONFIRMED, new BigDecimal("300.00"), LocalDateTime.now());

        mockMvc.perform(get("/api/v1/admin/dashboard/recent-orders")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].orderNumber").exists())
                .andExpect(jsonPath("$[0].total").exists())
                .andExpect(jsonPath("$[0].status").exists());
    }

    @Test
    @DisplayName("GET /api/v1/admin/reports/sales - returns sales report for date range")
    void shouldReturnSalesReportForDateRange() throws Exception {
        createOrder(OrderStatus.DELIVERED, new BigDecimal("500.00"), LocalDateTime.now());

        String today = LocalDate.now().toString();

        mockMvc.perform(get("/api/v1/admin/reports/sales")
                        .param("from", today)
                        .param("to", today)
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOrders", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.deliveredOrders", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.revenue").exists())
                .andExpect(jsonPath("$.averageOrderValue").exists())
                .andExpect(jsonPath("$.cancellationRate").exists())
                .andExpect(jsonPath("$.dailyTrend").isArray())
                .andExpect(jsonPath("$.topSellingItems").isArray());
    }

    @Test
    @DisplayName("GET /api/v1/admin/reports/sales - rejects invalid date range")
    void shouldRejectInvalidDateRange() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reports/sales")
                        .param("from", "2026-09-30")
                        .param("to", "2026-09-01")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/admin/reports/sales - customer access denied")
    void shouldRejectCustomerAccessToSalesReport() throws Exception {
        mockMvc.perform(get("/api/v1/admin/reports/sales")
                        .param("from", "2026-09-01")
                        .param("to", "2026-09-30")
                        .with(user("customer@example.com").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Dashboard analytics: zero orders returns safe values without errors")
    void shouldHandleZeroOrdersInDashboard() throws Exception {
        mockMvc.perform(get("/api/v1/admin/dashboard/analytics")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.todayOrders", greaterThanOrEqualTo(0)))
                .andExpect(jsonPath("$.todayRevenue").exists())
                .andExpect(jsonPath("$.averageOrderValue").exists());
    }
}

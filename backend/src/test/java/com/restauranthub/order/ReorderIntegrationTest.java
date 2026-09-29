package com.restauranthub.order;

import com.restauranthub.category.Category;
import com.restauranthub.category.CategoryRepository;
import com.restauranthub.food.Food;
import com.restauranthub.food.FoodRepository;
import com.restauranthub.user.User;
import com.restauranthub.user.UserRepository;
import com.restauranthub.user.UserRole;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class ReorderIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private FoodRepository foodRepository;

    @Autowired
    private OrderRepository orderRepository;

    private User customer1;
    private User customer2;
    private Category activeCategory;
    private Category inactiveCategory;
    private Food foodAvailable;
    private Food foodOutOfStock;
    private Food foodInactiveCat;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        customer1 = userRepository.findByEmailIgnoreCase("reorder_c1@example.com")
                .orElseGet(() -> {
                    User u = new User();
                    u.setEmail("reorder_c1@example.com");
                    u.setPasswordHash("hashedpass");
                    u.setFullName("Reorder Customer 1");
                    u.setPhone("9900334455");
                    u.setRole(UserRole.CUSTOMER);
                    return userRepository.save(u);
                });

        customer2 = userRepository.findByEmailIgnoreCase("reorder_c2@example.com")
                .orElseGet(() -> {
                    User u = new User();
                    u.setEmail("reorder_c2@example.com");
                    u.setPasswordHash("hashedpass");
                    u.setFullName("Reorder Customer 2");
                    u.setPhone("9900334456");
                    u.setRole(UserRole.CUSTOMER);
                    return userRepository.save(u);
                });

        activeCategory = categoryRepository.save(new Category("Reorder Active Cat", "Active category description", true));
        inactiveCategory = categoryRepository.save(new Category("Reorder Inactive Cat", "Inactive category description", false));

        foodAvailable = foodRepository.save(new Food(
                "Paneer Tikka", "Fresh cottage cheese", new BigDecimal("250.00"),
                new BigDecimal("4.5"), "paneer.jpg", true, true, true, activeCategory
        ));

        foodOutOfStock = foodRepository.save(new Food(
                "Dal Makhani", "Black lentils", new BigDecimal("180.00"),
                new BigDecimal("4.2"), "dal.jpg", true, false, false, activeCategory // available = false
        ));

        foodInactiveCat = foodRepository.save(new Food(
                "Mango Lassi", "Sweet beverage", new BigDecimal("90.00"),
                new BigDecimal("4.7"), "lassi.jpg", true, false, true, inactiveCategory // category inactive
        ));
    }

    @Test
    @DisplayName("Reorder preview uses current catalog price rather than historical order price")
    void reorderPreviewUsesCurrentCatalogPrice() throws Exception {
        // Historical order had foodAvailable at unitPrice = 200.00
        Order order = createBaseOrder(customer1);
        OrderItem item = new OrderItem(order, foodAvailable, "Paneer Tikka Old Name",
                new BigDecimal("200.00"), 2, new BigDecimal("400.00"));
        order.addItem(item);
        Order savedOrder = orderRepository.save(order);

        // Current catalog price is 250.00!
        mockMvc.perform(get("/api/v1/orders/" + savedOrder.getId() + "/reorder-preview")
                        .with(user(customer1.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId", is(savedOrder.getId().intValue())))
                .andExpect(jsonPath("$.canReorder", is(true)))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].foodId", is(foodAvailable.getId().intValue())))
                .andExpect(jsonPath("$.items[0].quantity", is(2)))
                .andExpect(jsonPath("$.items[0].currentPrice", is(250.00))) // CURRENT price, NOT 200.00!
                .andExpect(jsonPath("$.items[0].available", is(true)))
                .andExpect(jsonPath("$.unavailableItems", hasSize(0)));
    }

    @Test
    @DisplayName("Reorder another customer's order is rejected with 404 Not Found")
    void reorderAnotherCustomerOrderRejected() throws Exception {
        Order order = createBaseOrder(customer1);
        OrderItem item = new OrderItem(order, foodAvailable, foodAvailable.getName(),
                foodAvailable.getPrice(), 1, foodAvailable.getPrice());
        order.addItem(item);
        Order savedOrder = orderRepository.save(order);

        // Customer 2 attempts to preview Customer 1's order
        mockMvc.perform(get("/api/v1/orders/" + savedOrder.getId() + "/reorder-preview")
                        .with(user(customer2.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Partial reorder: Out of stock food and inactive category are placed in unavailableItems")
    void partialReorderCategorizesAvailableAndUnavailable() throws Exception {
        Order order = createBaseOrder(customer1);
        order.addItem(new OrderItem(order, foodAvailable, foodAvailable.getName(),
                new BigDecimal("200.00"), 1, new BigDecimal("200.00")));
        order.addItem(new OrderItem(order, foodOutOfStock, foodOutOfStock.getName(),
                new BigDecimal("150.00"), 2, new BigDecimal("300.00")));
        order.addItem(new OrderItem(order, foodInactiveCat, foodInactiveCat.getName(),
                new BigDecimal("80.00"), 1, new BigDecimal("80.00")));
        Order savedOrder = orderRepository.save(order);

        mockMvc.perform(get("/api/v1/orders/" + savedOrder.getId() + "/reorder-preview")
                        .with(user(customer1.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canReorder", is(true)))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].foodId", is(foodAvailable.getId().intValue())))
                .andExpect(jsonPath("$.unavailableItems", hasSize(2)))
                .andExpect(jsonPath("$.unavailableItems[?(@.foodId == " + foodOutOfStock.getId() + ")].reason")
                        .value("Item is currently out of stock"))
                .andExpect(jsonPath("$.unavailableItems[?(@.foodId == " + foodInactiveCat.getId() + ")].reason")
                        .value("Item's category is currently inactive"));
    }

    @Test
    @DisplayName("All unavailable reorder returns canReorder=false and empty items list")
    void allUnavailableReorder() throws Exception {
        Order order = createBaseOrder(customer1);
        order.addItem(new OrderItem(order, foodOutOfStock, foodOutOfStock.getName(),
                new BigDecimal("150.00"), 1, new BigDecimal("150.00")));
        order.addItem(new OrderItem(order, foodInactiveCat, foodInactiveCat.getName(),
                new BigDecimal("80.00"), 1, new BigDecimal("80.00")));
        Order savedOrder = orderRepository.save(order);

        mockMvc.perform(get("/api/v1/orders/" + savedOrder.getId() + "/reorder-preview")
                        .with(user(customer1.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canReorder", is(false)))
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.unavailableItems", hasSize(2)));
    }

    private Order createBaseOrder(User user) {
        Order order = new Order();
        order.setOrderNumber("RH-REORDER-TEST-" + System.nanoTime());
        order.setUser(user);
        order.setStatus(OrderStatus.DELIVERED);
        order.setPaymentMethod(PaymentMethod.COD);
        order.setRecipientName("Test Recipient");
        order.setRecipientPhone("9876543210");
        order.setAddressLine1("Street 1");
        order.setCity("Pune");
        order.setState("Maharashtra");
        order.setPincode("411001");
        order.setSubtotal(new BigDecimal("200.00"));
        order.setDeliveryFee(BigDecimal.ZERO);
        order.setTotal(new BigDecimal("200.00"));
        return order;
    }
}

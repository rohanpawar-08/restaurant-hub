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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class OrderIntegrationTest {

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

    @Autowired
    private com.restauranthub.serviceability.RestaurantServiceablePincodeRepository pincodeRepository;

    private User customer1;
    private User customer2;
    private Food activeFood1;
    private Food activeFood2;
    private Food unavailableFood;
    private Food inactiveCategoryFood;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        if (!pincodeRepository.existsByPincode("400020")) {
            pincodeRepository.save(new com.restauranthub.serviceability.RestaurantServiceablePincode("400020", true));
        }

        customer1 = userRepository.findByEmailIgnoreCase("customer1@example.com")
                .orElseGet(() -> userRepository.save(new User(
                        "Customer One",
                        "customer1@example.com",
                        "9900000001",
                        "hashed_pwd",
                        UserRole.CUSTOMER
                )));

        customer2 = userRepository.findByEmailIgnoreCase("customer2@example.com")
                .orElseGet(() -> userRepository.save(new User(
                        "Customer Two",
                        "customer2@example.com",
                        "9900000002",
                        "hashed_pwd",
                        UserRole.CUSTOMER
                )));

        Category cat = categoryRepository.findBySlug("test-category")
                .orElseGet(() -> categoryRepository.save(new Category("Test Category", "test-category")));

        Category inactiveCat = categoryRepository.findBySlug("inactive-cat")
                .orElseGet(() -> {
                    Category c = new Category("Inactive Cat", "inactive-cat");
                    c.setActive(false);
                    return categoryRepository.save(c);
                });

        activeFood1 = foodRepository.save(new Food(
                "Butter Chicken",
                "Delicious creamy chicken curry",
                new BigDecimal("350.00"),
                new BigDecimal("4.8"),
                "butter_chicken.jpg",
                false,
                true,
                true,
                cat
        ));

        activeFood2 = foodRepository.save(new Food(
                "Garlic Naan",
                "Clay oven baked flatbread",
                new BigDecimal("60.00"),
                new BigDecimal("4.7"),
                "garlic_naan.jpg",
                true,
                false,
                true,
                cat
        ));

        unavailableFood = foodRepository.save(new Food(
                "Seasonal Lobster",
                "Catch of the day",
                new BigDecimal("990.00"),
                new BigDecimal("4.9"),
                "lobster.jpg",
                false,
                false,
                false,
                cat
        ));

        inactiveCategoryFood = foodRepository.save(new Food(
                "Inactive Soup",
                "Soup from inactive category",
                new BigDecimal("150.00"),
                new BigDecimal("4.0"),
                "soup.jpg",
                true,
                false,
                true,
                inactiveCat
        ));
    }

    @Test
    @DisplayName("Unauthenticated POST /api/v1/orders should return 401 Unauthorized")
    void shouldRejectUnauthenticatedOrderPost() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Authenticated POST /api/v1/orders WITHOUT CSRF should return 403 Forbidden")
    void shouldRejectOrderPostWithoutCsrf() throws Exception {
        String json = String.format("""
                {
                    "items": [
                        {"foodId": %d, "quantity": 1}
                    ],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "400020"
                    },
                    "paymentMethod": "COD"
                }
                """, activeFood1.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Authenticated customer creates order with delivery snapshot -> 201 Created with orderNumber and snapshot")
    void shouldCreateOrderSuccessfullyAndPersistSnapshots() throws Exception {
        // activeFood1 = 350.00 * 1 = 350.00
        // activeFood2 = 60.00 * 2 = 120.00
        // subtotal = 470.00 (< 500.00 -> delivery fee = 40.00, grand total = 510.00)
        String json = String.format("""
                {
                    "items": [
                        {"foodId": %d, "quantity": 1},
                        {"foodId": %d, "quantity": 2}
                    ],
                    "delivery": {
                        "recipientName": "Rohan Pawar",
                        "phone": "9876543210",
                        "addressLine1": "House 10, Main Road",
                        "addressLine2": "Near Bus Stand",
                        "landmark": "Opposite Bank",
                        "city": "Kolhapur",
                        "state": "Maharashtra",
                        "pincode": "416001",
                        "deliveryInstructions": "Call before arriving"
                    },
                    "paymentMethod": "COD"
                }
                """, activeFood1.getId(), activeFood2.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.orderNumber", matchesPattern("^RH-\\d{8}-[A-Z0-9]{10}$")))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentMethod").value("COD"))
                .andExpect(jsonPath("$.subtotal").value(470.00))
                .andExpect(jsonPath("$.deliveryFee").value(40.00))
                .andExpect(jsonPath("$.total").value(510.00))
                .andExpect(jsonPath("$.delivery.recipientName").value("Rohan Pawar"))
                .andExpect(jsonPath("$.delivery.phone").value("9876543210"))
                .andExpect(jsonPath("$.delivery.addressLine1").value("House 10, Main Road"))
                .andExpect(jsonPath("$.delivery.addressLine2").value("Near Bus Stand"))
                .andExpect(jsonPath("$.delivery.landmark").value("Opposite Bank"))
                .andExpect(jsonPath("$.delivery.city").value("Kolhapur"))
                .andExpect(jsonPath("$.delivery.state").value("Maharashtra"))
                .andExpect(jsonPath("$.delivery.pincode").value("416001"))
                .andExpect(jsonPath("$.delivery.deliveryInstructions").value("Call before arriving"))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].foodName").value("Butter Chicken"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(350.00))
                .andExpect(jsonPath("$.items[0].lineTotal").value(350.00))
                .andExpect(jsonPath("$.items[1].foodName").value("Garlic Naan"))
                .andExpect(jsonPath("$.items[1].unitPrice").value(60.00))
                .andExpect(jsonPath("$.items[1].lineTotal").value(120.00));
    }

    @Test
    @DisplayName("Ordering unavailable food should return 400 Bad Request")
    void shouldRejectUnavailableFoodOrder() throws Exception {
        String json = String.format("""
                {
                    "items": [
                        {"foodId": %d, "quantity": 1}
                    ],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "400020"
                    },
                    "paymentMethod": "COD"
                }
                """, unavailableFood.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Ordering food from inactive category should return 400 Bad Request")
    void shouldRejectInactiveCategoryFoodOrder() throws Exception {
        String json = String.format("""
                {
                    "items": [
                        {"foodId": %d, "quantity": 1}
                    ],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "400020"
                    },
                    "paymentMethod": "COD"
                }
                """, inactiveCategoryFood.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Invalid Indian phone number rejected with 400 Bad Request")
    void shouldRejectInvalidIndianPhone() throws Exception {
        long initialCount = orderRepository.count();

        // Phone starting with 5 (invalid)
        String json = String.format("""
                {
                    "items": [{"foodId": %d, "quantity": 1}],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "5900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "400020"
                    },
                    "paymentMethod": "COD"
                }
                """, activeFood1.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors").exists());

        assertEquals(initialCount, orderRepository.count(), "Failed validation must create no order rows");
    }

    @Test
    @DisplayName("Invalid 6-digit PIN code rejected with 400 Bad Request")
    void shouldRejectInvalidPinCode() throws Exception {
        long initialCount = orderRepository.count();

        String json = String.format("""
                {
                    "items": [{"foodId": %d, "quantity": 1}],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "4000"
                    },
                    "paymentMethod": "COD"
                }
                """, activeFood1.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors").exists());

        assertEquals(initialCount, orderRepository.count());
    }

    @Test
    @DisplayName("Missing address line 1 rejected with 400 Bad Request")
    void shouldRejectMissingAddressLine1() throws Exception {
        String json = String.format("""
                {
                    "items": [{"foodId": %d, "quantity": 1}],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "400020"
                    },
                    "paymentMethod": "COD"
                }
                """, activeFood1.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Missing city or state rejected with 400 Bad Request")
    void shouldRejectMissingCityOrState() throws Exception {
        String json = String.format("""
                {
                    "items": [{"foodId": %d, "quantity": 1}],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "",
                        "state": "",
                        "pincode": "400020"
                    },
                    "paymentMethod": "COD"
                }
                """, activeFood1.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Oversized delivery instructions rejected with 400 Bad Request")
    void shouldRejectOversizedDeliveryInstructions() throws Exception {
        String longInstructions = "A".repeat(501);
        String json = String.format("""
                {
                    "items": [{"foodId": %d, "quantity": 1}],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "400020",
                        "deliveryInstructions": "%s"
                    },
                    "paymentMethod": "COD"
                }
                """, activeFood1.getId(), longInstructions);

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Customer can only access their own orders; cannot fetch another customer's order (404)")
    void shouldEnforceCustomerIsolation() throws Exception {
        // 1. Create order for Customer 1
        String json1 = String.format("""
                {
                    "items": [
                        {"foodId": %d, "quantity": 2}
                    ],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "400020"
                    },
                    "paymentMethod": "COD"
                }
                """, activeFood1.getId());

        String responseJson = mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json1))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long orderId1 = com.jayway.jsonpath.JsonPath.parse(responseJson).read("$.id", Long.class);

        // 2. Customer 1 can retrieve their own order
        mockMvc.perform(get("/api/v1/orders/" + orderId1)
                        .with(user("customer1@example.com").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId1))
                .andExpect(jsonPath("$.orderNumber").isNotEmpty());

        // 3. Customer 2 CANNOT retrieve Customer 1's order -> 404 Not Found
        mockMvc.perform(get("/api/v1/orders/" + orderId1)
                        .with(user("customer2@example.com").roles("CUSTOMER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // 4. Customer 2's order history does NOT contain Customer 1's order
        mockMvc.perform(get("/api/v1/orders")
                        .with(user("customer2@example.com").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("Submitting order with paymentMethod = UPI should return 400 Bad Request and create no Order rows")
    void shouldRejectUpiOrderAndEnsureNoRowsPersisted() throws Exception {
        long initialOrderCount = orderRepository.count();

        String json = String.format("""
                {
                    "items": [
                        {"foodId": %d, "quantity": 1}
                    ],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "400020"
                    },
                    "paymentMethod": "UPI"
                }
                """, activeFood1.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Online payment is not available yet. Please choose Cash on Delivery."));

        assertEquals(initialOrderCount, orderRepository.count(), "Order count must remain unchanged when payment method is rejected");
    }

    @Test
    @DisplayName("Submitting order with paymentMethod = CARD should return 400 Bad Request and create no Order rows")
    void shouldRejectCardOrderAndEnsureNoRowsPersisted() throws Exception {
        long initialOrderCount = orderRepository.count();

        String json = String.format("""
                {
                    "items": [
                        {"foodId": %d, "quantity": 1}
                    ],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "400020"
                    },
                    "paymentMethod": "CARD"
                }
                """, activeFood1.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Online payment is not available yet. Please choose Cash on Delivery."));

        assertEquals(initialOrderCount, orderRepository.count(), "Order count must remain unchanged when payment method is rejected");
    }

    @Test
    @DisplayName("Legacy order with null delivery snapshot responds gracefully without crashing")
    void shouldHandleLegacyOrderWithNullDeliveryGracefully() throws Exception {
        Order legacyOrder = new Order();
        legacyOrder.setUser(customer1);
        legacyOrder.setOrderNumber("RH-LEGACY-TEST-99");
        legacyOrder.setStatus(OrderStatus.CONFIRMED);
        legacyOrder.setPaymentMethod(PaymentMethod.COD);
        legacyOrder.setSubtotal(new BigDecimal("100.00"));
        legacyOrder.setDeliveryFee(new BigDecimal("40.00"));
        legacyOrder.setTotal(new BigDecimal("140.00"));
        // snapshot fields explicitly null
        legacyOrder.setRecipientName(null);
        legacyOrder.setRecipientPhone(null);
        legacyOrder.setAddressLine1(null);
        legacyOrder.setPincode(null);

        Order saved = orderRepository.save(legacyOrder);

        mockMvc.perform(get("/api/v1/orders/" + saved.getId())
                        .with(user("customer1@example.com").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.orderNumber").value("RH-LEGACY-TEST-99"))
                .andExpect(jsonPath("$.delivery").doesNotExist());
    }

    @Test
    @DisplayName("Creating an order via API automatically creates initial CONFIRMED status history in database")
    void shouldCreateInitialConfirmedStatusHistoryOnOrderCreation() throws Exception {
        String json = String.format("""
                {
                    "items": [
                        {"foodId": %d, "quantity": 1}
                    ],
                    "delivery": {
                        "recipientName": "Customer One",
                        "phone": "9900000001",
                        "addressLine1": "123 Marine Drive",
                        "city": "Mumbai",
                        "state": "Maharashtra",
                        "pincode": "400020"
                    },
                    "paymentMethod": "COD"
                }
                """, activeFood1.getId());

        String responseContent = mockMvc.perform(post("/api/v1/orders")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.confirmedAt").isNotEmpty())
                .andExpect(jsonPath("$.statusHistory", hasSize(1)))
                .andExpect(jsonPath("$.statusHistory[0].toStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.statusHistory[0].changedByRole").value("CUSTOMER"))
                .andReturn().getResponse().getContentAsString();

        // Verify that order details endpoint also returns the history
        Long orderId = com.jayway.jsonpath.JsonPath.parse(responseContent).read("$.id", Long.class);

        mockMvc.perform(get("/api/v1/orders/" + orderId + "/history")
                        .with(user("customer1@example.com").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].toStatus").value("CONFIRMED"));
    }

    @Test
    @DisplayName("Customer can cancel own CONFIRMED order with reason and status history is recorded")
    void shouldAllowCustomerToCancelOwnConfirmedOrder() throws Exception {
        Order order = new Order();
        order.setUser(customer1);
        order.setOrderNumber("RH-CANCEL-TEST-01");
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentMethod(PaymentMethod.COD);
        order.setSubtotal(new BigDecimal("350.00"));
        order.setDeliveryFee(new BigDecimal("40.00"));
        order.setTotal(new BigDecimal("390.00"));
        Order saved = orderRepository.save(order);

        String cancelJson = """
                {
                    "reason": "Ordered by mistake"
                }
                """;

        mockMvc.perform(post("/api/v1/orders/" + saved.getId() + "/cancel")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").value("Ordered by mistake"))
                .andExpect(jsonPath("$.cancelledByRole").value("CUSTOMER"))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty());

        // Verify history endpoint
        mockMvc.perform(get("/api/v1/orders/" + saved.getId() + "/history")
                        .with(user("customer1@example.com").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].toStatus").value("CANCELLED"))
                .andExpect(jsonPath("$[0].changedByRole").value("CUSTOMER"));
    }

    @Test
    @DisplayName("Customer cannot cancel PREPARING order and receives 409 Conflict")
    void shouldRejectCustomerCancellationWhenPreparingWith409() throws Exception {
        Order order = new Order();
        order.setUser(customer1);
        order.setOrderNumber("RH-CANCEL-TEST-02");
        order.setStatus(OrderStatus.PREPARING);
        order.setPaymentMethod(PaymentMethod.COD);
        order.setSubtotal(new BigDecimal("350.00"));
        order.setDeliveryFee(new BigDecimal("40.00"));
        order.setTotal(new BigDecimal("390.00"));
        Order saved = orderRepository.save(order);

        String cancelJson = """
                {
                    "reason": "Change of plans"
                }
                """;

        mockMvc.perform(post("/api/v1/orders/" + saved.getId() + "/cancel")
                        .with(user("customer1@example.com").roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cancelJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("can no longer be cancelled")));
    }

    @Test
    @DisplayName("Customer API never exposes adminNote, but Admin API does")
    void customerApiNeverExposesAdminNote() throws Exception {
        User admin = userRepository.findByEmailIgnoreCase("admin@example.com")
                .orElseGet(() -> userRepository.save(new User(
                        "Admin User",
                        "admin@example.com",
                        "9900000099",
                        "hashed_pwd",
                        UserRole.ADMIN
                )));

        Order order = new Order();
        order.setUser(customer1);
        order.setOrderNumber("RH-NOTE-TEST-01");
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentMethod(PaymentMethod.COD);
        order.setSubtotal(new BigDecimal("350.00"));
        order.setDeliveryFee(new BigDecimal("40.00"));
        order.setTotal(new BigDecimal("390.00"));
        order.setAdminNote("Internal staff note: VIP customer");
        Order saved = orderRepository.save(order);

        // Customer retrieval: adminNote MUST NOT be present
        mockMvc.perform(get("/api/v1/orders/" + saved.getId())
                        .with(user("customer1@example.com").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminNote").doesNotExist());

        // Admin retrieval: adminNote MUST be present
        mockMvc.perform(get("/api/v1/admin/orders/" + saved.getId())
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminNote").value("Internal staff note: VIP customer"));
    }

    @Test
    @DisplayName("OptimisticLockingFailureException maps to 409 Conflict")
    void shouldMapOptimisticLockFailureToConflict() {
        com.restauranthub.common.exception.GlobalExceptionHandler handler = new com.restauranthub.common.exception.GlobalExceptionHandler();
        org.springframework.orm.ObjectOptimisticLockingFailureException ex =
                new org.springframework.orm.ObjectOptimisticLockingFailureException(Order.class, 1L);

        org.springframework.http.ResponseEntity<com.restauranthub.common.exception.ErrorResponse> response =
                handler.handleOptimisticLockingFailureException(ex, null);

        assertEquals(org.springframework.http.HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(409, response.getBody().status());
        assertEquals("This order was updated by another user. Refresh and try again.", response.getBody().message());
    }
}

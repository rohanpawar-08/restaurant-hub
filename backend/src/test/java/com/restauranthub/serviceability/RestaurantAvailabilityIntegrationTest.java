package com.restauranthub.serviceability;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restauranthub.category.Category;
import com.restauranthub.category.CategoryRepository;
import com.restauranthub.food.Food;
import com.restauranthub.food.FoodRepository;
import com.restauranthub.order.OrderRepository;
import com.restauranthub.order.OrderStatusHistoryRepository;
import com.restauranthub.serviceability.dto.CreateServiceablePincodeRequest;
import com.restauranthub.serviceability.dto.UpdateOperatingHourRequest;
import com.restauranthub.settings.RestaurantSettings;
import com.restauranthub.settings.RestaurantSettingsRepository;
import com.restauranthub.user.User;
import com.restauranthub.user.UserRepository;
import com.restauranthub.user.UserRole;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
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

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class RestaurantAvailabilityIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    private RestaurantSettingsRepository settingsRepository;

    @Autowired
    private RestaurantServiceablePincodeRepository pincodeRepository;

    @Autowired
    private RestaurantOperatingHoursRepository operatingHoursRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private FoodRepository foodRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderStatusHistoryRepository statusHistoryRepository;

    private User adminUser;
    private User customerUser;
    private Food testFood;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        adminUser = userRepository.findByEmailIgnoreCase("avail.admin@example.com")
                .orElseGet(() -> userRepository.save(new User(
                        "Admin Avail",
                        "avail.admin@example.com",
                        "9876540099",
                        "password123",
                        UserRole.ADMIN
                )));

        customerUser = userRepository.findByEmailIgnoreCase("avail.cust@example.com")
                .orElseGet(() -> userRepository.save(new User(
                        "Customer Avail",
                        "avail.cust@example.com",
                        "9876540098",
                        "password123",
                        UserRole.CUSTOMER
                )));

        Category category = categoryRepository.findBySlug("avail-cat")
                .orElseGet(() -> categoryRepository.save(new Category("Avail Category", "avail-cat")));

        testFood = foodRepository.save(new Food(
                "Paneer Tikka Masala",
                "Rich cottage cheese curry",
                new BigDecimal("280.00"),
                new BigDecimal("4.8"),
                "paneer_tikka.jpg",
                true,
                false,
                true,
                category
        ));

        // Ensure settings are set with known minimum order
        RestaurantSettings settings = settingsRepository.findActiveSettings().orElseGet(RestaurantSettings::new);
        settings.setAcceptingOrders(true);
        settings.setMinimumOrderAmount(new BigDecimal("200.00"));
        settingsRepository.save(settings);

        // Ensure 416001 is active and 416099 is inactive/absent
        if (!pincodeRepository.existsByPincode("416001")) {
            pincodeRepository.save(new RestaurantServiceablePincode("416001", true));
        }
    }

    @Test
    @DisplayName("GET /api/v1/restaurant/availability?pincode=416001 returns serviceability details")
    void shouldCheckPublicAvailabilityForServiceablePin() throws Exception {
        mockMvc.perform(get("/api/v1/restaurant/availability")
                        .param("pincode", "416001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptingOrders", is(true)))
                .andExpect(jsonPath("$.pincodeServiceable", is(true)))
                .andExpect(jsonPath("$.canPlaceOrder", is(true)))
                .andExpect(jsonPath("$.minimumOrderAmount", is(200.0)))
                .andExpect(jsonPath("$.message", is("Delivery is available for PIN code 416001.")));
    }

    @Test
    @DisplayName("GET /api/v1/restaurant/availability with unknown PIN returns non-serviceable message")
    void shouldCheckPublicAvailabilityForUnknownPin() throws Exception {
        mockMvc.perform(get("/api/v1/restaurant/availability")
                        .param("pincode", "999888"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pincodeServiceable", is(false)))
                .andExpect(jsonPath("$.canPlaceOrder", is(false)))
                .andExpect(jsonPath("$.message", is("Delivery is not available for PIN code 999888.")));
    }

    @Test
    @DisplayName("GET /api/v1/restaurant/operating-hours returns weekly 7-day schedule")
    void shouldGetPublicOperatingHours() throws Exception {
        mockMvc.perform(get("/api/v1/restaurant/operating-hours"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)));
    }

    @Test
    @DisplayName("Admin PIN management: CRUD and duplicate validation")
    void shouldManageServiceablePincodes() throws Exception {
        // 1. List PINs
        mockMvc.perform(get("/api/v1/admin/serviceable-pincodes")
                        .with(user(adminUser.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));

        // 2. Add unique PIN
        CreateServiceablePincodeRequest createReq = new CreateServiceablePincodeRequest("416005", true);
        String createdJson = mockMvc.perform(post("/api/v1/admin/serviceable-pincodes")
                        .with(user(adminUser.getEmail()).roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pincode", is("416005")))
                .andExpect(jsonPath("$.active", is(true)))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long createdId = com.jayway.jsonpath.JsonPath.parse(createdJson).read("$.id", Long.class);

        // 3. Reject duplicate PIN
        mockMvc.perform(post("/api/v1/admin/serviceable-pincodes")
                        .with(user(adminUser.getEmail()).roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("PIN code 416005 already exists.")));

        // 4. Toggle PIN status
        mockMvc.perform(patch("/api/v1/admin/serviceable-pincodes/" + createdId + "/toggle")
                        .with(user(adminUser.getEmail()).roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active", is(false)));

        // 5. Delete PIN
        mockMvc.perform(delete("/api/v1/admin/serviceable-pincodes/" + createdId)
                        .with(user(adminUser.getEmail()).roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Admin Operating Hours: Bulk update weekly hours")
    void shouldUpdateOperatingHours() throws Exception {
        List<UpdateOperatingHourRequest> updates = List.of(
                new UpdateOperatingHourRequest(DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(22, 0), false),
                new UpdateOperatingHourRequest(DayOfWeek.TUESDAY, LocalTime.of(10, 0), LocalTime.of(22, 0), false),
                new UpdateOperatingHourRequest(DayOfWeek.WEDNESDAY, LocalTime.of(10, 0), LocalTime.of(22, 0), false),
                new UpdateOperatingHourRequest(DayOfWeek.THURSDAY, LocalTime.of(10, 0), LocalTime.of(22, 0), false),
                new UpdateOperatingHourRequest(DayOfWeek.FRIDAY, LocalTime.of(10, 0), LocalTime.of(23, 0), false),
                new UpdateOperatingHourRequest(DayOfWeek.SATURDAY, LocalTime.of(10, 0), LocalTime.of(23, 0), false),
                new UpdateOperatingHourRequest(DayOfWeek.SUNDAY, null, null, true)
        );

        mockMvc.perform(put("/api/v1/admin/operating-hours")
                        .with(user(adminUser.getEmail()).roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updates)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)));
    }

    @Test
    @DisplayName("Order placement: Rejection when PIN code is unserviceable creates no order or history records")
    void shouldRejectOrderWithUnserviceablePincodeAndPersistNoRecords() throws Exception {
        long initialOrderCount = orderRepository.count();
        long initialHistoryCount = statusHistoryRepository.count();

        String orderJson = String.format("""
                {
                    "items": [{"foodId": %d, "quantity": 1}],
                    "delivery": {
                        "recipientName": "Customer Avail",
                        "phone": "9876540098",
                        "addressLine1": "Near Lake",
                        "city": "Kolhapur",
                        "state": "Maharashtra",
                        "pincode": "999888"
                    },
                    "paymentMethod": "COD"
                }
                """, testFood.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user(customerUser.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("Delivery is not available for PIN code 999888.")));

        assertEquals(initialOrderCount, orderRepository.count());
        assertEquals(initialHistoryCount, statusHistoryRepository.count());
    }

    @Test
    @DisplayName("Order placement: Rejection when subtotal is below minimum order amount creates no records")
    void shouldRejectOrderBelowMinimumOrderAmountAndPersistNoRecords() throws Exception {
        // Set minimum order amount higher than food item (price = 280.00, min = 500.00)
        RestaurantSettings settings = settingsRepository.findActiveSettings().orElseGet(RestaurantSettings::new);
        settings.setMinimumOrderAmount(new BigDecimal("500.00"));
        settingsRepository.save(settings);

        long initialOrderCount = orderRepository.count();
        long initialHistoryCount = statusHistoryRepository.count();

        String orderJson = String.format("""
                {
                    "items": [{"foodId": %d, "quantity": 1}],
                    "delivery": {
                        "recipientName": "Customer Avail",
                        "phone": "9876540098",
                        "addressLine1": "Near Lake",
                        "city": "Kolhapur",
                        "state": "Maharashtra",
                        "pincode": "416001"
                    },
                    "paymentMethod": "COD"
                }
                """, testFood.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user(customerUser.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("Minimum order amount is ₹500.00.")));

        assertEquals(initialOrderCount, orderRepository.count());
        assertEquals(initialHistoryCount, statusHistoryRepository.count());
    }

    @Test
    @DisplayName("Order placement: Rejection when acceptingOrders is false")
    void shouldRejectOrderWhenAcceptingOrdersIsFalse() throws Exception {
        RestaurantSettings settings = settingsRepository.findActiveSettings().orElseGet(RestaurantSettings::new);
        settings.setAcceptingOrders(false);
        settingsRepository.save(settings);

        String orderJson = String.format("""
                {
                    "items": [{"foodId": %d, "quantity": 1}],
                    "delivery": {
                        "recipientName": "Customer Avail",
                        "phone": "9876540098",
                        "addressLine1": "Near Lake",
                        "city": "Kolhapur",
                        "state": "Maharashtra",
                        "pincode": "416001"
                    },
                    "paymentMethod": "COD"
                }
                """, testFood.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user(customerUser.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Order placement: Success when subtotal meets minimum order amount and PIN is serviceable")
    void shouldSucceedWhenMeetingMinimumAndServiceablePin() throws Exception {
        String orderJson = String.format("""
                {
                    "items": [{"foodId": %d, "quantity": 1}],
                    "delivery": {
                        "recipientName": "Customer Avail",
                        "phone": "9876540098",
                        "addressLine1": "Near Lake",
                        "city": "Kolhapur",
                        "state": "Maharashtra",
                        "pincode": "416001"
                    },
                    "paymentMethod": "COD"
                }
                """, testFood.getId());

        mockMvc.perform(post("/api/v1/orders")
                        .with(user(customerUser.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.delivery.pincode", is("416001")))
                .andExpect(jsonPath("$.subtotal", is(280.0)))
                .andExpect(jsonPath("$.status", is("CONFIRMED")));
    }
}

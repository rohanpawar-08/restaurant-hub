package com.restauranthub.address;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.restauranthub.address.dto.CreateAddressRequest;
import com.restauranthub.address.dto.UpdateAddressRequest;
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
import java.math.BigDecimal;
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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
class CustomerAddressIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerAddressRepository addressRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private FoodRepository foodRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private User customer1;
    private User customer2;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        customer1 = userRepository.findByEmailIgnoreCase("cust_addr_1@example.com")
                .orElseGet(() -> {
                    User u = new User();
                    u.setEmail("cust_addr_1@example.com");
                    u.setPasswordHash("hashedpass");
                    u.setFullName("Customer One");
                    u.setPhone("9900112233");
                    u.setRole(UserRole.CUSTOMER);
                    return userRepository.save(u);
                });

        customer2 = userRepository.findByEmailIgnoreCase("cust_addr_2@example.com")
                .orElseGet(() -> {
                    User u = new User();
                    u.setEmail("cust_addr_2@example.com");
                    u.setPasswordHash("hashedpass");
                    u.setFullName("Customer Two");
                    u.setPhone("9900112234");
                    u.setRole(UserRole.CUSTOMER);
                    return userRepository.save(u);
                });
    }

    @Test
    @DisplayName("Create address, auto-default on first, and list addresses")
    void createAddressAndAutoDefault() throws Exception {
        CreateAddressRequest req = new CreateAddressRequest(
                "Home", "Rohan Pawar", "9876543210",
                "Flat 101, Star Heights", "Near Garden", "Behind Temple",
                "Pune", "Maharashtra", "411001", false
        );

        mockMvc.perform(post("/api/v1/addresses")
                        .with(user(customer1.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.label", is("Home")))
                .andExpect(jsonPath("$.recipientName", is("Rohan Pawar")))
                .andExpect(jsonPath("$.recipientPhone", is("9876543210")))
                .andExpect(jsonPath("$.pincode", is("411001")))
                .andExpect(jsonPath("$.isDefault", is(true))); // First address automatically becomes default

        mockMvc.perform(get("/api/v1/addresses")
                        .with(user(customer1.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].isDefault", is(true)));
    }

    @Test
    @DisplayName("Invalid phone format is rejected with 400 Bad Request")
    void invalidPhoneRejected() throws Exception {
        CreateAddressRequest req = new CreateAddressRequest(
                "Home", "Rohan Pawar", "12345", // invalid phone
                "Flat 101, Star Heights", null, null,
                "Pune", "Maharashtra", "411001", false
        );

        mockMvc.perform(post("/api/v1/addresses")
                        .with(user(customer1.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Bad Request")));
    }

    @Test
    @DisplayName("Invalid PIN code format is rejected with 400 Bad Request")
    void invalidPincodeRejected() throws Exception {
        CreateAddressRequest req = new CreateAddressRequest(
                "Home", "Rohan Pawar", "9876543210",
                "Flat 101, Star Heights", null, null,
                "Pune", "Maharashtra", "41100", // 5 digits instead of 6
                false
        );

        mockMvc.perform(post("/api/v1/addresses")
                        .with(user(customer1.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Bad Request")));
    }

    @Test
    @DisplayName("Enforce maximum 10 saved addresses per customer")
    void maxTenAddressesEnforced() throws Exception {
        for (int i = 1; i <= 10; i++) {
            CustomerAddress a = new CustomerAddress(
                    customer1, "Label " + i, "Name " + i, "9876543210",
                    "Address line " + i, null, null,
                    "Pune", "Maharashtra", "411001", i == 1
            );
            addressRepository.save(a);
        }

        CreateAddressRequest req11 = new CreateAddressRequest(
                "11th Address", "Name 11", "9876543210",
                "Some line 11", null, null,
                "Pune", "Maharashtra", "411001", false
        );

        mockMvc.perform(post("/api/v1/addresses")
                        .with(user(customer1.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req11)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("maximum limit of 10 saved addresses")));
    }

    @Test
    @DisplayName("Atomically set new default address via PUT and PATCH endpoints")
    void changeDefaultAtomically() throws Exception {
        CustomerAddress a1 = addressRepository.save(new CustomerAddress(
                customer1, "Home", "Rohan", "9876543210",
                "Line 1", null, null, "Pune", "Maharashtra", "411001", true
        ));
        CustomerAddress a2 = addressRepository.save(new CustomerAddress(
                customer1, "Work", "Rohan Office", "9876543210",
                "Line 2", null, null, "Pune", "Maharashtra", "411057", false
        ));

        // Use PUT /api/v1/addresses/{id}/default to make a2 the default
        mockMvc.perform(put("/api/v1/addresses/" + a2.getId() + "/default")
                        .with(user(customer1.getEmail()).roles("CUSTOMER"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(a2.getId().intValue())))
                .andExpect(jsonPath("$.isDefault", is(true)));

        // Verify in DB that only a2 is default now
        List<CustomerAddress> all = addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(customer1.getId());
        assertEquals(2, all.size());
        assertTrue(all.get(0).getIsDefault());
        assertEquals(a2.getId(), all.get(0).getId());
        assertFalse(all.get(1).getIsDefault());

        // Use PATCH /api/v1/addresses/{id}/default to make a1 default again
        mockMvc.perform(patch("/api/v1/addresses/" + a1.getId() + "/default")
                        .with(user(customer1.getEmail()).roles("CUSTOMER"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(a1.getId().intValue())))
                .andExpect(jsonPath("$.isDefault", is(true)));
    }

    @Test
    @DisplayName("Update address details and verify updates")
    void updateAddress() throws Exception {
        CustomerAddress a1 = addressRepository.save(new CustomerAddress(
                customer1, "Home", "Rohan", "9876543210",
                "Line 1", null, null, "Pune", "Maharashtra", "411001", true
        ));

        UpdateAddressRequest updateReq = new UpdateAddressRequest(
                "Home Sweet Home", "Rohan Pawar", "9876543210",
                "Line 1 Renovated", "Near New Metro", "Opp Mall",
                "Pune", "Maharashtra", "411001", true
        );

        mockMvc.perform(put("/api/v1/addresses/" + a1.getId())
                        .with(user(customer1.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label", is("Home Sweet Home")))
                .andExpect(jsonPath("$.addressLine1", is("Line 1 Renovated")))
                .andExpect(jsonPath("$.landmark", is("Opp Mall")));
    }

    @Test
    @DisplayName("Delete default address promotes another existing address to default")
    void deleteDefaultAddressPromotesAnother() throws Exception {
        CustomerAddress a1 = addressRepository.save(new CustomerAddress(
                customer1, "Home", "Rohan", "9876543210",
                "Line 1", null, null, "Pune", "Maharashtra", "411001", true
        ));
        CustomerAddress a2 = addressRepository.save(new CustomerAddress(
                customer1, "Work", "Rohan Office", "9876543210",
                "Line 2", null, null, "Pune", "Maharashtra", "411057", false
        ));

        mockMvc.perform(delete("/api/v1/addresses/" + a1.getId())
                        .with(user(customer1.getEmail()).roles("CUSTOMER"))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        List<CustomerAddress> remaining = addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(customer1.getId());
        assertEquals(1, remaining.size());
        assertEquals(a2.getId(), remaining.get(0).getId());
        assertTrue(remaining.get(0).getIsDefault(), "Remaining address should be promoted to default");
    }

    @Test
    @DisplayName("Cross-customer access blocked: Customer 2 cannot read, edit, default, or delete Customer 1 address")
    void crossCustomerAccessBlocked() throws Exception {
        CustomerAddress a1 = addressRepository.save(new CustomerAddress(
                customer1, "Secret Home", "Rohan", "9876543210",
                "Private Line 1", null, null, "Pune", "Maharashtra", "411001", true
        ));

        // GET
        mockMvc.perform(get("/api/v1/addresses/" + a1.getId())
                        .with(user(customer2.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isNotFound());

        // PUT edit
        UpdateAddressRequest updateReq = new UpdateAddressRequest(
                "Hacked", "Hacker", "9876543210",
                "Line 1", null, null, "Pune", "Maharashtra", "411001", false
        );
        mockMvc.perform(put("/api/v1/addresses/" + a1.getId())
                        .with(user(customer2.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isNotFound());

        // PUT default
        mockMvc.perform(put("/api/v1/addresses/" + a1.getId() + "/default")
                        .with(user(customer2.getEmail()).roles("CUSTOMER"))
                        .with(csrf()))
                .andExpect(status().isNotFound());

        // DELETE
        mockMvc.perform(delete("/api/v1/addresses/" + a1.getId())
                        .with(user(customer2.getEmail()).roles("CUSTOMER"))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Saved address edit or deletion does NOT mutate existing order delivery snapshot")
    void addressEditDoesNotMutateOrderSnapshot() throws Exception {
        // Customer 1 creates an address
        CustomerAddress addr = addressRepository.save(new CustomerAddress(
                customer1, "Home", "Original Recipient", "9876543210",
                "Original Address Line 1", "Original Line 2", "Original Landmark",
                "Original City", "Original State", "411001", true
        ));

        // Create an order simulating checkout using this address snapshot
        Order order = new Order();
        order.setOrderNumber("RH-SNAP-TEST01");
        order.setUser(customer1);
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentMethod(PaymentMethod.COD);
        order.setRecipientName(addr.getRecipientName());
        order.setRecipientPhone(addr.getRecipientPhone());
        order.setAddressLine1(addr.getAddressLine1());
        order.setAddressLine2(addr.getAddressLine2());
        order.setLandmark(addr.getLandmark());
        order.setCity(addr.getCity());
        order.setState(addr.getState());
        order.setPincode(addr.getPincode());
        order.setSubtotal(new BigDecimal("200.00"));
        order.setDeliveryFee(new BigDecimal("40.00"));
        order.setTotal(new BigDecimal("240.00"));

        Order savedOrder = orderRepository.save(order);

        // Customer edits their saved address
        UpdateAddressRequest updateReq = new UpdateAddressRequest(
                "Home Modified", "Completely New Person", "9999999999",
                "New Address Line 999", "New Suite", "New Tower",
                "Mumbai", "Maharashtra", "400001", true
        );

        mockMvc.perform(put("/api/v1/addresses/" + addr.getId())
                        .with(user(customer1.getEmail()).roles("CUSTOMER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk());

        // Assert order delivery snapshot in DB remains completely unchanged
        Order fetchedOrder = orderRepository.findById(savedOrder.getId()).orElseThrow();
        assertEquals("Original Recipient", fetchedOrder.getRecipientName());
        assertEquals("9876543210", fetchedOrder.getRecipientPhone());
        assertEquals("Original Address Line 1", fetchedOrder.getAddressLine1());
        assertEquals("Original Landmark", fetchedOrder.getLandmark());
        assertEquals("Original City", fetchedOrder.getCity());
        assertEquals("411001", fetchedOrder.getPincode());

        // Now delete the saved address
        mockMvc.perform(delete("/api/v1/addresses/" + addr.getId())
                        .with(user(customer1.getEmail()).roles("CUSTOMER"))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        // Assert order delivery snapshot in DB is STILL untouched
        Order fetchedOrderAfterDelete = orderRepository.findById(savedOrder.getId()).orElseThrow();
        assertEquals("Original Recipient", fetchedOrderAfterDelete.getRecipientName());
        assertEquals("411001", fetchedOrderAfterDelete.getPincode());
    }
}

package com.restauranthub.serviceability;

import com.restauranthub.order.exception.OrdersClosedException;
import com.restauranthub.serviceability.dto.CreateServiceablePincodeRequest;
import com.restauranthub.serviceability.dto.OperatingHourResponse;
import com.restauranthub.serviceability.dto.RestaurantAvailabilityResponse;
import com.restauranthub.serviceability.dto.ServiceablePincodeResponse;
import com.restauranthub.serviceability.dto.UpdateOperatingHourRequest;
import com.restauranthub.serviceability.dto.UpdateServiceablePincodeRequest;
import com.restauranthub.serviceability.exception.DuplicatePincodeException;
import com.restauranthub.serviceability.exception.InvalidPincodeException;
import com.restauranthub.serviceability.exception.MinimumOrderAmountException;
import com.restauranthub.serviceability.exception.RestaurantClosedException;
import com.restauranthub.serviceability.exception.ServiceablePincodeUnavailableException;
import com.restauranthub.settings.RestaurantSettings;
import com.restauranthub.settings.RestaurantSettingsRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
class RestaurantAvailabilityServiceTest {

    @Mock
    private RestaurantSettingsRepository settingsRepository;

    @Mock
    private RestaurantServiceablePincodeRepository pincodeRepository;

    @Mock
    private RestaurantOperatingHoursRepository operatingHoursRepository;

    private RestaurantSettings defaultSettings;
    private ZoneId kolkataZone;

    @BeforeEach
    void setUp() {
        kolkataZone = ZoneId.of("Asia/Kolkata");
        defaultSettings = new RestaurantSettings();
        defaultSettings.setRestaurantName("RestaurantHub");
        defaultSettings.setAcceptingOrders(true);
        defaultSettings.setTimezone("Asia/Kolkata");
        defaultSettings.setMinimumOrderAmount(new BigDecimal("250.00"));
        defaultSettings.setDeliveryFee(new BigDecimal("40.00"));
        defaultSettings.setFreeDeliveryThreshold(new BigDecimal("500.00"));
        defaultSettings.setEstimatedDeliveryMinutes(35);
    }

    private RestaurantAvailabilityService createServiceWithTime(String isoInstant) {
        Clock fixedClock = Clock.fixed(Instant.parse(isoInstant), kolkataZone);
        return new RestaurantAvailabilityService(
                settingsRepository,
                pincodeRepository,
                operatingHoursRepository,
                fixedClock
        );
    }

    @Nested
    @DisplayName("Operating Hours & Timezone Evaluation with Fixed Clock")
    class OperatingHoursEvaluationTests {

        private List<RestaurantOperatingHour> standardWeekHours;

        @BeforeEach
        void initHours() {
            standardWeekHours = new ArrayList<>();
            // Monday to Saturday: 09:00 - 23:00
            for (DayOfWeek day : DayOfWeek.values()) {
                if (day == DayOfWeek.SUNDAY) {
                    // Sunday: Closed
                    standardWeekHours.add(new RestaurantOperatingHour(day, null, null, true));
                } else if (day == DayOfWeek.FRIDAY) {
                    // Friday: Overnight 18:00 to 02:00 (Saturday morning)
                    standardWeekHours.add(new RestaurantOperatingHour(day, LocalTime.of(18, 0), LocalTime.of(2, 0), false));
                } else {
                    // Standard: 10:00 to 22:00
                    standardWeekHours.add(new RestaurantOperatingHour(day, LocalTime.of(10, 0), LocalTime.of(22, 0), false));
                }
            }
        }

        @Test
        @DisplayName("Should report open when within standard hours on a weekday")
        void shouldBeOpenDuringStandardHours() {
            // Wednesday 2026-09-30 15:30 IST (10:00 UTC)
            RestaurantAvailabilityService service = createServiceWithTime("2026-09-30T10:00:00Z");
            when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(defaultSettings));
            when(operatingHoursRepository.findAll()).thenReturn(standardWeekHours);

            assertTrue(service.isCurrentlyOpen());
        }

        @Test
        @DisplayName("Should report closed when before opening time on a weekday")
        void shouldBeClosedBeforeOpeningTime() {
            // Wednesday 2026-09-30 08:30 IST (03:00 UTC)
            RestaurantAvailabilityService service = createServiceWithTime("2026-09-30T03:00:00Z");
            when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(defaultSettings));
            when(operatingHoursRepository.findAll()).thenReturn(standardWeekHours);

            assertFalse(service.isCurrentlyOpen());
        }

        @Test
        @DisplayName("Should report closed when after closing time on a weekday")
        void shouldBeClosedAfterClosingTime() {
            // Wednesday 2026-09-30 22:30 IST (17:00 UTC)
            RestaurantAvailabilityService service = createServiceWithTime("2026-09-30T17:00:00Z");
            when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(defaultSettings));
            when(operatingHoursRepository.findAll()).thenReturn(standardWeekHours);

            assertFalse(service.isCurrentlyOpen());
        }

        @Test
        @DisplayName("Should report closed on a configured closed day (Sunday)")
        void shouldBeClosedOnSunday() {
            // Sunday 2026-10-04 14:00 IST (08:30 UTC)
            RestaurantAvailabilityService service = createServiceWithTime("2026-10-04T08:30:00Z");
            when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(defaultSettings));
            when(operatingHoursRepository.findAll()).thenReturn(standardWeekHours);

            assertFalse(service.isCurrentlyOpen());
        }

        @Test
        @DisplayName("Overnight schedule: Should report open on Friday evening after start (e.g. 21:00 IST)")
        void shouldBeOpenFridayEveningOvernight() {
            // Friday 2026-10-02 21:00 IST (15:30 UTC)
            RestaurantAvailabilityService service = createServiceWithTime("2026-10-02T15:30:00Z");
            when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(defaultSettings));
            when(operatingHoursRepository.findAll()).thenReturn(standardWeekHours);

            assertTrue(service.isCurrentlyOpen());
        }

        @Test
        @DisplayName("Overnight schedule: Should report open on Saturday early morning before Friday close (e.g. 01:30 IST)")
        void shouldBeOpenSaturdayEarlyMorningFromFridayOvernight() {
            // Saturday 2026-10-03 01:30 IST (Friday 2026-10-02 20:00 UTC)
            RestaurantAvailabilityService service = createServiceWithTime("2026-10-02T20:00:00Z");
            when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(defaultSettings));
            when(operatingHoursRepository.findAll()).thenReturn(standardWeekHours);

            assertTrue(service.isCurrentlyOpen());
        }

        @Test
        @DisplayName("Overnight schedule: Should report closed on Saturday morning after Friday close (e.g. 03:00 IST)")
        void shouldBeClosedSaturdayMorningAfterOvernightEnd() {
            // Saturday 2026-10-03 03:00 IST (Friday 2026-10-02 21:30 UTC)
            RestaurantAvailabilityService service = createServiceWithTime("2026-10-02T21:30:00Z");
            when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(defaultSettings));
            when(operatingHoursRepository.findAll()).thenReturn(standardWeekHours);

            assertFalse(service.isCurrentlyOpen());
        }
    }

    @Nested
    @DisplayName("Serviceable PIN Code & Order Placement Rules")
    class ServiceabilityAndOrderPlacementTests {

        private RestaurantAvailabilityService service;

        @BeforeEach
        void initService() {
            // Wednesday 14:00 IST
            service = createServiceWithTime("2026-09-30T08:30:00Z");
            when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(defaultSettings));
            List<RestaurantOperatingHour> hours = List.of(
                    new RestaurantOperatingHour(DayOfWeek.WEDNESDAY, LocalTime.of(9, 0), LocalTime.of(23, 0), false)
            );
            when(operatingHoursRepository.findAll()).thenReturn(hours);
        }

        @Test
        @DisplayName("Should accept order when acceptingOrders=true, restaurant open, PIN serviceable, and subtotal >= minimum")
        void shouldPassAllOrderPlacementValidations() {
            when(pincodeRepository.existsByPincodeAndActiveTrue("416001")).thenReturn(true);

            // Subtotal 300.00 >= minimum 250.00
            service.validateOrderPlacement("416001", new BigDecimal("300.00"));
        }

        @Test
        @DisplayName("Should accept order when subtotal exactly matches minimum order amount")
        void shouldAcceptOrderWhenSubtotalExactlyEqualsMinimum() {
            when(pincodeRepository.existsByPincodeAndActiveTrue("416001")).thenReturn(true);

            // Subtotal 250.00 == minimum 250.00
            service.validateOrderPlacement("416001", new BigDecimal("250.00"));
        }

        @Test
        @DisplayName("Should reject order with MinimumOrderAmountException when subtotal < minimum")
        void shouldRejectWhenSubtotalBelowMinimum() {
            when(pincodeRepository.existsByPincodeAndActiveTrue("416001")).thenReturn(true);

            MinimumOrderAmountException ex = assertThrows(
                    MinimumOrderAmountException.class,
                    () -> service.validateOrderPlacement("416001", new BigDecimal("249.99"))
            );
            assertEquals("Minimum order amount is ₹250.00.", ex.getMessage());
            assertEquals(new BigDecimal("250.00"), ex.getMinimumOrderAmount());
        }

        @Test
        @DisplayName("Should reject order with OrdersClosedException when acceptingOrders is false")
        void shouldRejectWhenAcceptingOrdersFalse() {
            defaultSettings.setAcceptingOrders(false);

            OrdersClosedException ex = assertThrows(
                    OrdersClosedException.class,
                    () -> service.validateOrderPlacement("416001", new BigDecimal("300.00"))
            );
            assertEquals("Restaurant is currently not accepting orders.", ex.getMessage());
        }

        @Test
        @DisplayName("Should reject order with RestaurantClosedException when operating schedule indicates closed")
        void shouldRejectWhenRestaurantClosed() {
            List<RestaurantOperatingHour> closedHours = List.of(
                    new RestaurantOperatingHour(DayOfWeek.WEDNESDAY, LocalTime.of(9, 0), LocalTime.of(23, 0), true)
            );
            when(operatingHoursRepository.findAll()).thenReturn(closedHours);

            RestaurantClosedException ex = assertThrows(
                    RestaurantClosedException.class,
                    () -> service.validateOrderPlacement("416001", new BigDecimal("300.00"))
            );
            assertEquals("Restaurant is currently closed.", ex.getMessage());
        }

        @Test
        @DisplayName("Should reject order with InvalidPincodeException when PIN format is invalid")
        void shouldRejectInvalidPincode() {
            assertThrows(InvalidPincodeException.class, () -> service.validateOrderPlacement("41600", new BigDecimal("300.00")));
            assertThrows(InvalidPincodeException.class, () -> service.validateOrderPlacement("4160001", new BigDecimal("300.00")));
            assertThrows(InvalidPincodeException.class, () -> service.validateOrderPlacement("ABCDEF", new BigDecimal("300.00")));
            assertThrows(InvalidPincodeException.class, () -> service.validateOrderPlacement(null, new BigDecimal("300.00")));
        }

        @Test
        @DisplayName("Should reject order with ServiceablePincodeUnavailableException when PIN code is unknown or inactive")
        void shouldRejectUnknownOrInactivePincode() {
            when(pincodeRepository.existsByPincodeAndActiveTrue("999999")).thenReturn(false);

            ServiceablePincodeUnavailableException ex = assertThrows(
                    ServiceablePincodeUnavailableException.class,
                    () -> service.validateOrderPlacement("999999", new BigDecimal("300.00"))
            );
            assertEquals("Delivery is not available for PIN code 999999.", ex.getMessage());
        }
    }

    @Nested
    @DisplayName("Public Availability Endpoint Computation")
    class PublicAvailabilityEndpointTests {

        private RestaurantAvailabilityService service;

        @BeforeEach
        void initService() {
            service = createServiceWithTime("2026-09-30T08:30:00Z"); // Wed 14:00 IST
            when(settingsRepository.findActiveSettings()).thenReturn(Optional.of(defaultSettings));
            List<RestaurantOperatingHour> hours = List.of(
                    new RestaurantOperatingHour(DayOfWeek.WEDNESDAY, LocalTime.of(9, 0), LocalTime.of(23, 0), false)
            );
            when(operatingHoursRepository.findAll()).thenReturn(hours);
        }

        @Test
        @DisplayName("Check availability with serviceable active PIN")
        void shouldReturnServiceableResponse() {
            when(pincodeRepository.existsByPincodeAndActiveTrue("416001")).thenReturn(true);

            RestaurantAvailabilityResponse response = service.checkAvailability("416001");
            assertTrue(response.acceptingOrders());
            assertTrue(response.currentlyOpen());
            assertTrue(response.pincodeServiceable());
            assertTrue(response.canPlaceOrder());
            assertEquals(new BigDecimal("250.00"), response.minimumOrderAmount());
            assertEquals(new BigDecimal("40.00"), response.deliveryFee());
            assertEquals(new BigDecimal("500.00"), response.freeDeliveryThreshold());
            assertEquals(35, response.estimatedDeliveryMinutes());
            assertEquals("Delivery is available for PIN code 416001.", response.message());
        }

        @Test
        @DisplayName("Check availability with unserviceable PIN")
        void shouldReturnUnserviceableResponse() {
            when(pincodeRepository.existsByPincodeAndActiveTrue("416099")).thenReturn(false);

            RestaurantAvailabilityResponse response = service.checkAvailability("416099");
            assertTrue(response.acceptingOrders());
            assertTrue(response.currentlyOpen());
            assertFalse(response.pincodeServiceable());
            assertFalse(response.canPlaceOrder());
            assertEquals("Delivery is not available for PIN code 416099.", response.message());
        }

        @Test
        @DisplayName("Check availability without PIN returns prompt message")
        void shouldReturnPromptWithoutPincode() {
            RestaurantAvailabilityResponse response = service.checkAvailability(null);
            assertTrue(response.acceptingOrders());
            assertTrue(response.currentlyOpen());
            assertFalse(response.canPlaceOrder());
            assertEquals("Please enter your 6-digit delivery PIN code to verify serviceability.", response.message());
        }
    }

    @Nested
    @DisplayName("Admin PIN & Operating Hours Management")
    class AdminManagementTests {

        private RestaurantAvailabilityService service;

        @BeforeEach
        void initService() {
            service = createServiceWithTime("2026-09-30T08:30:00Z");
        }

        @Test
        @DisplayName("Should create serviceable PIN code successfully")
        void shouldCreatePincodeSuccessfully() {
            when(pincodeRepository.existsByPincode("416002")).thenReturn(false);
            when(pincodeRepository.save(any(RestaurantServiceablePincode.class))).thenAnswer(inv -> {
                RestaurantServiceablePincode p = inv.getArgument(0);
                p.setId(10L);
                return p;
            });

            ServiceablePincodeResponse resp = service.createServiceablePincode(
                    new CreateServiceablePincodeRequest("416002", true)
            );
            assertNotNull(resp);
            assertEquals("416002", resp.pincode());
            assertTrue(resp.active());
        }

        @Test
        @DisplayName("Should reject duplicate PIN code creation")
        void shouldRejectDuplicatePincode() {
            when(pincodeRepository.existsByPincode("416001")).thenReturn(true);

            assertThrows(DuplicatePincodeException.class, () ->
                    service.createServiceablePincode(new CreateServiceablePincodeRequest("416001", true))
            );
        }

        @Test
        @DisplayName("Should toggle PIN active status")
        void shouldTogglePincodeStatus() {
            RestaurantServiceablePincode existing = new RestaurantServiceablePincode("416001", true);
            existing.setId(5L);
            when(pincodeRepository.findById(5L)).thenReturn(Optional.of(existing));
            when(pincodeRepository.save(any(RestaurantServiceablePincode.class))).thenAnswer(inv -> inv.getArgument(0));

            ServiceablePincodeResponse toggled = service.toggleServiceablePincode(5L);
            assertFalse(toggled.active());
        }

        @Test
        @DisplayName("Should validate operating hours request when open/close are identical")
        void shouldRejectIdenticalOpenCloseWhenNotClosed() {
            UpdateOperatingHourRequest req = new UpdateOperatingHourRequest(
                    DayOfWeek.MONDAY,
                    LocalTime.of(10, 0),
                    LocalTime.of(10, 0),
                    false
            );

            assertThrows(IllegalArgumentException.class, () -> service.updateOperatingHour(DayOfWeek.MONDAY, req));
        }
    }
}

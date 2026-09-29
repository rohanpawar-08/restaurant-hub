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
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Focused, authoritative service for restaurant availability, operating hours,
 * delivery PIN code serviceability, and minimum order rules.
 *
 * Employs injected Clock and configured restaurant timezone (default: Asia/Kolkata)
 * to ensure deterministic business time calculations and robust overnight schedule handling.
 */
@Service
public class RestaurantAvailabilityService {

    private static final Logger log = LoggerFactory.getLogger(RestaurantAvailabilityService.class);
    private static final Pattern PINCODE_PATTERN = Pattern.compile("^[1-9][0-9]{5}$");
    private static final String DEFAULT_TIMEZONE = "Asia/Kolkata";

    private final RestaurantSettingsRepository settingsRepository;
    private final RestaurantServiceablePincodeRepository pincodeRepository;
    private final RestaurantOperatingHoursRepository operatingHoursRepository;
    private final Clock clock;

    public RestaurantAvailabilityService(
            RestaurantSettingsRepository settingsRepository,
            RestaurantServiceablePincodeRepository pincodeRepository,
            RestaurantOperatingHoursRepository operatingHoursRepository,
            Clock clock
    ) {
        this.settingsRepository = settingsRepository;
        this.pincodeRepository = pincodeRepository;
        this.operatingHoursRepository = operatingHoursRepository;
        this.clock = clock;
    }

    /**
     * Resolves the configured restaurant ZoneId.
     */
    public ZoneId getRestaurantZoneId(RestaurantSettings settings) {
        String tz = settings != null && settings.getTimezone() != null ? settings.getTimezone().trim() : DEFAULT_TIMEZONE;
        try {
            return ZoneId.of(tz);
        } catch (Exception e) {
            log.warn("Invalid timezone '{}' configured in restaurant settings, falling back to {}", tz, DEFAULT_TIMEZONE);
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }

    /**
     * Obtains the current ZonedDateTime in restaurant local time.
     */
    public ZonedDateTime getRestaurantCurrentTime() {
        RestaurantSettings settings = settingsRepository.findActiveSettings().orElse(null);
        ZoneId zoneId = getRestaurantZoneId(settings);
        return clock.instant().atZone(zoneId);
    }

    /**
     * Determines whether the restaurant is currently open according to weekly operating hours.
     * Accurately supports overnight shifts spanning midnight (e.g. 18:00 -> 02:00 next day).
     */
    @Transactional(readOnly = true)
    public boolean isCurrentlyOpen() {
        RestaurantSettings settings = settingsRepository.findActiveSettings().orElse(null);
        ZoneId zoneId = getRestaurantZoneId(settings);
        ZonedDateTime now = clock.instant().atZone(zoneId);
        return isRestaurantOpenAt(now);
    }

    /**
     * Evaluates open/closed state for a specific ZonedDateTime.
     */
    public boolean isRestaurantOpenAt(ZonedDateTime dateTime) {
        DayOfWeek today = dateTime.getDayOfWeek();
        LocalTime currentTime = dateTime.toLocalTime();
        DayOfWeek yesterday = today.minus(1);

        List<RestaurantOperatingHour> allHours = operatingHoursRepository.findAll();
        if (allHours.isEmpty()) {
            // Fallback to legacy single opening/closing time on RestaurantSettings if available
            RestaurantSettings settings = settingsRepository.findActiveSettings().orElse(null);
            if (settings != null && settings.getOpeningTime() != null && settings.getClosingTime() != null) {
                LocalTime open = settings.getOpeningTime();
                LocalTime close = settings.getClosingTime();
                if (open.isBefore(close)) {
                    return !currentTime.isBefore(open) && !currentTime.isAfter(close);
                } else if (open.isAfter(close)) {
                    return !currentTime.isBefore(open) || !currentTime.isAfter(close);
                }
            }
            return true; // default open if unconfigured
        }

        RestaurantOperatingHour todaySchedule = allHours.stream()
                .filter(h -> h.getDayOfWeek() == today)
                .findFirst()
                .orElse(null);

        // 1. Check today's shift
        if (todaySchedule != null && !Boolean.TRUE.equals(todaySchedule.getClosed())
                && todaySchedule.getOpenTime() != null && todaySchedule.getCloseTime() != null) {
            LocalTime open = todaySchedule.getOpenTime();
            LocalTime close = todaySchedule.getCloseTime();

            if (open.isBefore(close)) {
                // Standard intra-day hours (e.g. 09:00 to 23:00)
                if (!currentTime.isBefore(open) && !currentTime.isAfter(close)) {
                    return true;
                }
            } else if (open.isAfter(close)) {
                // Overnight shift starting today (e.g. 18:00 to 02:00) - current time is in the evening part
                if (!currentTime.isBefore(open)) {
                    return true;
                }
            }
        }

        // 2. Check yesterday's overnight shift spillover into today's early morning
        RestaurantOperatingHour yesterdaySchedule = allHours.stream()
                .filter(h -> h.getDayOfWeek() == yesterday)
                .findFirst()
                .orElse(null);

        if (yesterdaySchedule != null && !Boolean.TRUE.equals(yesterdaySchedule.getClosed())
                && yesterdaySchedule.getOpenTime() != null && yesterdaySchedule.getCloseTime() != null) {
            LocalTime yOpen = yesterdaySchedule.getOpenTime();
            LocalTime yClose = yesterdaySchedule.getCloseTime();

            if (yOpen.isAfter(yClose)) {
                // Yesterday opened late and closes today in early morning
                if (!currentTime.isAfter(yClose)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Checks serviceability for a customer-provided PIN code.
     */
    @Transactional(readOnly = true)
    public boolean isPincodeServiceable(String pincode) {
        if (pincode == null || !PINCODE_PATTERN.matcher(pincode.trim()).matches()) {
            return false;
        }
        return pincodeRepository.existsByPincodeAndActiveTrue(pincode.trim());
    }

    /**
     * Computes the public availability response for UX display.
     */
    @Transactional(readOnly = true)
    public RestaurantAvailabilityResponse checkAvailability(String pincode) {
        RestaurantSettings settings = settingsRepository.findActiveSettings().orElseGet(RestaurantSettings::new);
        boolean acceptingOrders = Boolean.TRUE.equals(settings.getAcceptingOrders());
        boolean currentlyOpen = isCurrentlyOpen();

        Boolean pincodeServiceable = null;
        if (pincode != null && !pincode.isBlank()) {
            String cleanPin = pincode.trim();
            pincodeServiceable = PINCODE_PATTERN.matcher(cleanPin).matches()
                    && pincodeRepository.existsByPincodeAndActiveTrue(cleanPin);
        }

        boolean canPlaceOrder = acceptingOrders && currentlyOpen && Boolean.TRUE.equals(pincodeServiceable);

        String message;
        if (!acceptingOrders) {
            message = "Restaurant is currently not accepting orders.";
        } else if (!currentlyOpen) {
            message = "Restaurant is currently closed.";
        } else if (pincode != null && !pincode.isBlank()) {
            if (Boolean.TRUE.equals(pincodeServiceable)) {
                message = "Delivery is available for PIN code " + pincode.trim() + ".";
            } else {
                message = "Delivery is not available for PIN code " + pincode.trim() + ".";
            }
        } else {
            message = "Please enter your 6-digit delivery PIN code to verify serviceability.";
        }

        BigDecimal minOrder = settings.getMinimumOrderAmount() != null
                ? settings.getMinimumOrderAmount()
                : BigDecimal.ZERO;
        BigDecimal deliveryFee = settings.getDeliveryFee() != null
                ? settings.getDeliveryFee()
                : new BigDecimal("40.00");
        BigDecimal freeDeliveryThreshold = settings.getFreeDeliveryThreshold() != null
                ? settings.getFreeDeliveryThreshold()
                : new BigDecimal("500.00");
        Integer estMinutes = settings.getEstimatedDeliveryMinutes() != null
                ? settings.getEstimatedDeliveryMinutes()
                : 35;

        return new RestaurantAvailabilityResponse(
                acceptingOrders,
                currentlyOpen,
                pincodeServiceable,
                canPlaceOrder,
                minOrder,
                deliveryFee,
                freeDeliveryThreshold,
                estMinutes,
                message
        );
    }

    /**
     * Authoritative backend validation enforced during order creation.
     * Validates accepting orders, operating hours, active serviceable PIN code,
     * and authoritative calculated subtotal >= minimum order amount.
     */
    @Transactional(readOnly = true)
    public void validateOrderPlacement(String pincode, BigDecimal calculatedSubtotal) {
        RestaurantSettings settings = settingsRepository.findActiveSettings().orElseGet(RestaurantSettings::new);

        // 1. Accepting orders toggle
        if (!Boolean.TRUE.equals(settings.getAcceptingOrders())) {
            throw new OrdersClosedException("Restaurant is currently not accepting orders.");
        }

        // 2. Weekly operating hours
        if (!isCurrentlyOpen()) {
            throw new RestaurantClosedException("Restaurant is currently closed.");
        }

        // 3. Serviceable PIN code
        if (pincode == null || !PINCODE_PATTERN.matcher(pincode.trim()).matches()) {
            throw new InvalidPincodeException("PIN code must be a valid 6-digit Indian postal code.");
        }
        String cleanPin = pincode.trim();
        if (!pincodeRepository.existsByPincodeAndActiveTrue(cleanPin)) {
            throw new ServiceablePincodeUnavailableException(cleanPin);
        }

        // 4. Minimum order amount
        BigDecimal minOrder = settings.getMinimumOrderAmount() != null
                ? settings.getMinimumOrderAmount()
                : BigDecimal.ZERO;
        if (calculatedSubtotal != null && calculatedSubtotal.compareTo(minOrder) < 0) {
            throw new MinimumOrderAmountException(minOrder, calculatedSubtotal);
        }
    }

    // =========================================================================
    // Admin Serviceable PIN Management
    // =========================================================================

    @Transactional(readOnly = true)
    public List<ServiceablePincodeResponse> getAllServiceablePincodes() {
        return pincodeRepository.findAllByOrderByPincodeAsc().stream()
                .map(ServiceablePincodeResponse::fromEntity)
                .toList();
    }

    @Transactional
    public ServiceablePincodeResponse createServiceablePincode(CreateServiceablePincodeRequest request) {
        String pin = request.pincode().trim();
        if (!PINCODE_PATTERN.matcher(pin).matches()) {
            throw new InvalidPincodeException("PIN code must be a valid 6-digit Indian postal code.");
        }
        if (pincodeRepository.existsByPincode(pin)) {
            throw new DuplicatePincodeException(pin);
        }

        RestaurantServiceablePincode entity = new RestaurantServiceablePincode();
        entity.setPincode(pin);
        entity.setActive(request.active() != null ? request.active() : true);
        entity.setCreatedAt(LocalDateTime.now(clock));
        entity.setUpdatedAt(LocalDateTime.now(clock));

        RestaurantServiceablePincode saved = pincodeRepository.save(entity);
        return ServiceablePincodeResponse.fromEntity(saved);
    }

    @Transactional
    public ServiceablePincodeResponse updateServiceablePincode(Long id, UpdateServiceablePincodeRequest request) {
        RestaurantServiceablePincode entity = pincodeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Serviceable PIN code not found with ID: " + id));

        if (request.pincode() != null && !request.pincode().isBlank()) {
            String pin = request.pincode().trim();
            if (!PINCODE_PATTERN.matcher(pin).matches()) {
                throw new InvalidPincodeException("PIN code must be a valid 6-digit Indian postal code.");
            }
            if (!pin.equals(entity.getPincode()) && pincodeRepository.existsByPincode(pin)) {
                throw new DuplicatePincodeException(pin);
            }
            entity.setPincode(pin);
        }

        if (request.active() != null) {
            entity.setActive(request.active());
        }
        entity.setUpdatedAt(LocalDateTime.now(clock));

        RestaurantServiceablePincode saved = pincodeRepository.save(entity);
        return ServiceablePincodeResponse.fromEntity(saved);
    }

    @Transactional
    public ServiceablePincodeResponse toggleServiceablePincode(Long id) {
        RestaurantServiceablePincode entity = pincodeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Serviceable PIN code not found with ID: " + id));

        entity.setActive(!Boolean.TRUE.equals(entity.getActive()));
        entity.setUpdatedAt(LocalDateTime.now(clock));

        RestaurantServiceablePincode saved = pincodeRepository.save(entity);
        return ServiceablePincodeResponse.fromEntity(saved);
    }

    @Transactional
    public void deleteServiceablePincode(Long id) {
        if (!pincodeRepository.existsById(id)) {
            throw new IllegalArgumentException("Serviceable PIN code not found with ID: " + id);
        }
        pincodeRepository.deleteById(id);
    }

    // =========================================================================
    // Admin Weekly Operating Hours Management
    // =========================================================================

    @Transactional
    public List<OperatingHourResponse> getAllOperatingHours() {
        List<RestaurantOperatingHour> hours = operatingHoursRepository.findAllByOrderByDayOfWeekAsc();
        if (hours.size() < 7) {
            // Seed any missing days with standard defaults (09:00 to 23:00)
            for (DayOfWeek day : DayOfWeek.values()) {
                boolean exists = hours.stream().anyMatch(h -> h.getDayOfWeek() == day);
                if (!exists) {
                    RestaurantOperatingHour newHour = new RestaurantOperatingHour(
                            day,
                            LocalTime.of(9, 0),
                            LocalTime.of(23, 0),
                            false
                    );
                    newHour.setCreatedAt(LocalDateTime.now(clock));
                    newHour.setUpdatedAt(LocalDateTime.now(clock));
                    operatingHoursRepository.save(newHour);
                }
            }
            hours = operatingHoursRepository.findAllByOrderByDayOfWeekAsc();
        }

        // Return ordered Monday to Sunday
        List<RestaurantOperatingHour> sorted = new ArrayList<>(hours);
        sorted.sort(Comparator.comparingInt(h -> h.getDayOfWeek().getValue()));
        return sorted.stream().map(OperatingHourResponse::fromEntity).toList();
    }

    @Transactional
    public List<OperatingHourResponse> updateAllOperatingHours(List<UpdateOperatingHourRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new IllegalArgumentException("Operating hours list cannot be empty.");
        }

        for (UpdateOperatingHourRequest req : requests) {
            validateOperatingHourRequest(req);
            RestaurantOperatingHour entity = operatingHoursRepository.findByDayOfWeek(req.dayOfWeek())
                    .orElseGet(() -> new RestaurantOperatingHour(req.dayOfWeek(), null, null, false));

            entity.setClosed(Boolean.TRUE.equals(req.closed()));
            if (!Boolean.TRUE.equals(req.closed())) {
                entity.setOpenTime(req.openTime());
                entity.setCloseTime(req.closeTime());
            } else {
                entity.setOpenTime(req.openTime());
                entity.setCloseTime(req.closeTime());
            }
            entity.setUpdatedAt(LocalDateTime.now(clock));
            operatingHoursRepository.save(entity);
        }

        return getAllOperatingHours();
    }

    @Transactional
    public OperatingHourResponse updateOperatingHour(DayOfWeek dayOfWeek, UpdateOperatingHourRequest request) {
        validateOperatingHourRequest(request);
        RestaurantOperatingHour entity = operatingHoursRepository.findByDayOfWeek(dayOfWeek)
                .orElseGet(() -> new RestaurantOperatingHour(dayOfWeek, null, null, false));

        entity.setClosed(Boolean.TRUE.equals(request.closed()));
        entity.setOpenTime(request.openTime());
        entity.setCloseTime(request.closeTime());
        entity.setUpdatedAt(LocalDateTime.now(clock));

        RestaurantOperatingHour saved = operatingHoursRepository.save(entity);
        return OperatingHourResponse.fromEntity(saved);
    }

    private void validateOperatingHourRequest(UpdateOperatingHourRequest req) {
        if (req.dayOfWeek() == null) {
            throw new IllegalArgumentException("Day of week is required.");
        }
        if (!Boolean.TRUE.equals(req.closed())) {
            if (req.openTime() == null || req.closeTime() == null) {
                throw new IllegalArgumentException(
                        "Open time and close time are required when restaurant is not closed on " + req.dayOfWeek()
                );
            }
            if (req.openTime().equals(req.closeTime())) {
                throw new IllegalArgumentException(
                        "Open time and close time cannot be identical on " + req.dayOfWeek()
                );
            }
        }
    }
}

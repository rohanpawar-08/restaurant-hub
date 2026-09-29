package com.restauranthub.serviceability;

import com.restauranthub.serviceability.dto.OperatingHourResponse;
import com.restauranthub.serviceability.dto.RestaurantAvailabilityResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST Controller exposing restaurant availability, operating schedule,
 * and delivery serviceability checks.
 */
@Tag(name = "Restaurant Availability", description = "Public availability checks, delivery serviceability, and operating hours")
@RestController
@RequestMapping("/api/v1/restaurant")
public class RestaurantAvailabilityController {

    private final RestaurantAvailabilityService availabilityService;

    public RestaurantAvailabilityController(RestaurantAvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    /**
     * Checks restaurant availability and PIN code serviceability for customer UX.
     * Publicly accessible.
     */
    @Operation(summary = "Check restaurant availability and PIN code serviceability",
            description = "Returns accepting orders status, live open/closed status according to weekly schedule, PIN serviceability, minimum order amount, and fee policies")
    @ApiResponse(responseCode = "200", description = "Availability status evaluated successfully")
    @GetMapping("/availability")
    public ResponseEntity<RestaurantAvailabilityResponse> checkAvailability(
            @RequestParam(name = "pincode", required = false) String pincode
    ) {
        RestaurantAvailabilityResponse response = availabilityService.checkAvailability(pincode);
        return ResponseEntity.ok(response);
    }

    /**
     * Returns weekly restaurant operating hours for customer informational display.
     * Publicly accessible.
     */
    @Operation(summary = "Get weekly operating hours", description = "Retrieves public operating schedule from Monday through Sunday")
    @ApiResponse(responseCode = "200", description = "Operating hours retrieved successfully")
    @GetMapping("/operating-hours")
    public ResponseEntity<List<OperatingHourResponse>> getOperatingHours() {
        return ResponseEntity.ok(availabilityService.getAllOperatingHours());
    }
}

package com.restauranthub.serviceability;

import com.restauranthub.serviceability.dto.OperatingHourResponse;
import com.restauranthub.serviceability.dto.UpdateOperatingHourRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.DayOfWeek;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative REST Controller for managing weekly restaurant operating hours.
 * Requires ROLE_ADMIN.
 */
@Tag(name = "Admin Operating Hours", description = "Administrative weekly operating hours management")
@RestController
@RequestMapping("/api/v1/admin/operating-hours")
public class AdminOperatingHoursController {

    private final RestaurantAvailabilityService availabilityService;

    public AdminOperatingHoursController(RestaurantAvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @Operation(summary = "Get weekly operating hours for administration", description = "Retrieves schedule for all 7 weekdays (Requires ROLE_ADMIN)")
    @GetMapping
    public ResponseEntity<List<OperatingHourResponse>> getOperatingHours() {
        return ResponseEntity.ok(availabilityService.getAllOperatingHours());
    }

    @Operation(summary = "Update all weekly operating hours", description = "Bulk updates schedule for all days (Requires ROLE_ADMIN and CSRF token)")
    @PutMapping
    public ResponseEntity<List<OperatingHourResponse>> updateAllOperatingHours(
            @Valid @RequestBody List<UpdateOperatingHourRequest> requests
    ) {
        return ResponseEntity.ok(availabilityService.updateAllOperatingHours(requests));
    }

    @Operation(summary = "Update single day operating hours", description = "Updates open/close time and closed status for one day (Requires ROLE_ADMIN and CSRF token)")
    @PutMapping("/{dayOfWeek}")
    public ResponseEntity<OperatingHourResponse> updateDayOperatingHour(
            @PathVariable DayOfWeek dayOfWeek,
            @Valid @RequestBody UpdateOperatingHourRequest request
    ) {
        return ResponseEntity.ok(availabilityService.updateOperatingHour(dayOfWeek, request));
    }
}

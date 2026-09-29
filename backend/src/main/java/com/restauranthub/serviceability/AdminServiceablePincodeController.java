package com.restauranthub.serviceability;

import com.restauranthub.common.exception.ErrorResponse;
import com.restauranthub.serviceability.dto.CreateServiceablePincodeRequest;
import com.restauranthub.serviceability.dto.ServiceablePincodeResponse;
import com.restauranthub.serviceability.dto.UpdateServiceablePincodeRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative REST Controller for managing serviceable delivery PIN codes.
 * Requires ROLE_ADMIN.
 */
@Tag(name = "Admin Serviceable PINs", description = "Administrative delivery serviceable PIN code management")
@RestController
@RequestMapping("/api/v1/admin/serviceable-pincodes")
public class AdminServiceablePincodeController {

    private final RestaurantAvailabilityService availabilityService;

    public AdminServiceablePincodeController(RestaurantAvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @Operation(summary = "List all serviceable PIN codes", description = "Retrieves all configured PIN codes (Requires ROLE_ADMIN)")
    @GetMapping
    public ResponseEntity<List<ServiceablePincodeResponse>> getAllPincodes() {
        return ResponseEntity.ok(availabilityService.getAllServiceablePincodes());
    }

    @Operation(summary = "Add new serviceable PIN code", description = "Creates a new delivery PIN code (Requires ROLE_ADMIN and CSRF token)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "PIN code added successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid PIN code format",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Duplicate PIN code",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<ServiceablePincodeResponse> createPincode(
            @Valid @RequestBody CreateServiceablePincodeRequest request
    ) {
        ServiceablePincodeResponse created = availabilityService.createServiceablePincode(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @Operation(summary = "Update serviceable PIN code", description = "Updates PIN or active status (Requires ROLE_ADMIN and CSRF token)")
    @PutMapping("/{id}")
    public ResponseEntity<ServiceablePincodeResponse> updatePincode(
            @PathVariable Long id,
            @Valid @RequestBody UpdateServiceablePincodeRequest request
    ) {
        return ResponseEntity.ok(availabilityService.updateServiceablePincode(id, request));
    }

    @Operation(summary = "Toggle active status of PIN code", description = "Quick activate/deactivate toggle (Requires ROLE_ADMIN and CSRF token)")
    @PatchMapping("/{id}/toggle")
    public ResponseEntity<ServiceablePincodeResponse> togglePincode(@PathVariable Long id) {
        return ResponseEntity.ok(availabilityService.toggleServiceablePincode(id));
    }

    @Operation(summary = "Delete serviceable PIN code", description = "Removes a PIN code from serviceability (Requires ROLE_ADMIN and CSRF token)")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePincode(@PathVariable Long id) {
        availabilityService.deleteServiceablePincode(id);
        return ResponseEntity.noContent().build();
    }
}

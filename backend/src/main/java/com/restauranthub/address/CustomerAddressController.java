package com.restauranthub.address;

import com.restauranthub.address.dto.CreateAddressRequest;
import com.restauranthub.address.dto.CustomerAddressResponse;
import com.restauranthub.address.dto.UpdateAddressRequest;
import com.restauranthub.common.exception.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Customer Addresses", description = "Endpoints for customer saved delivery addresses management")
@RestController
@RequestMapping("/api/v1/addresses")
public class CustomerAddressController {

    private final CustomerAddressService addressService;

    public CustomerAddressController(CustomerAddressService addressService) {
        this.addressService = addressService;
    }

    @Operation(summary = "List saved addresses", description = "Retrieves all saved addresses for the authenticated customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Addresses retrieved successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = CustomerAddressResponse.class)))),
            @ApiResponse(responseCode = "401", description = "Authentication required",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<List<CustomerAddressResponse>> getAddresses(Principal principal) {
        ensureAuthenticated(principal);
        return ResponseEntity.ok(addressService.getCustomerAddresses(principal.getName()));
    }

    @Operation(summary = "Get address by ID", description = "Retrieves a single saved address by ID for the authenticated customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Address retrieved successfully"),
            @ApiResponse(responseCode = "404", description = "Address not found or not owned by user",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{id}")
    public ResponseEntity<CustomerAddressResponse> getAddress(@PathVariable Long id, Principal principal) {
        ensureAuthenticated(principal);
        return ResponseEntity.ok(addressService.getCustomerAddress(id, principal.getName()));
    }

    @Operation(summary = "Create saved address", description = "Saves a new delivery address for the authenticated customer (max 10)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Address saved successfully"),
            @ApiResponse(responseCode = "400", description = "Validation failed or address limit exceeded",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<CustomerAddressResponse> createAddress(
            @Valid @RequestBody CreateAddressRequest request,
            Principal principal
    ) {
        ensureAuthenticated(principal);
        CustomerAddressResponse created = addressService.createAddress(request, principal.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @Operation(summary = "Update saved address", description = "Updates an existing saved address for the authenticated customer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Address updated successfully"),
            @ApiResponse(responseCode = "404", description = "Address not found or not owned by user",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/{id}")
    public ResponseEntity<CustomerAddressResponse> updateAddress(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAddressRequest request,
            Principal principal
    ) {
        ensureAuthenticated(principal);
        CustomerAddressResponse updated = addressService.updateAddress(id, request, principal.getName());
        return ResponseEntity.ok(updated);
    }

    @Operation(summary = "Set address as default", description = "Marks the specified address as the customer's primary default address")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Default address updated"),
            @ApiResponse(responseCode = "404", description = "Address not found or not owned by user",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PutMapping("/{id}/default")
    public ResponseEntity<CustomerAddressResponse> setDefaultAddressPut(@PathVariable Long id, Principal principal) {
        ensureAuthenticated(principal);
        return ResponseEntity.ok(addressService.setDefaultAddress(id, principal.getName()));
    }

    @PatchMapping("/{id}/default")
    public ResponseEntity<CustomerAddressResponse> setDefaultAddressPatch(@PathVariable Long id, Principal principal) {
        ensureAuthenticated(principal);
        return ResponseEntity.ok(addressService.setDefaultAddress(id, principal.getName()));
    }

    @Operation(summary = "Delete saved address", description = "Deletes a saved address for the authenticated customer")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Address deleted successfully"),
            @ApiResponse(responseCode = "404", description = "Address not found or not owned by user",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAddress(@PathVariable Long id, Principal principal) {
        ensureAuthenticated(principal);
        addressService.deleteAddress(id, principal.getName());
        return ResponseEntity.noContent().build();
    }

    private void ensureAuthenticated(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new BadCredentialsException("User is not authenticated.");
        }
    }
}

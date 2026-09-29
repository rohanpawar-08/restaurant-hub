package com.restauranthub.address;

import com.restauranthub.address.dto.CreateAddressRequest;
import com.restauranthub.address.dto.CustomerAddressResponse;
import com.restauranthub.address.dto.UpdateAddressRequest;
import com.restauranthub.address.exception.AddressNotFoundException;
import com.restauranthub.address.exception.MaxSavedAddressesException;
import com.restauranthub.user.User;
import com.restauranthub.user.UserRepository;
import java.util.List;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerAddressService {

    public static final int MAX_SAVED_ADDRESSES_PER_USER = 10;

    private final CustomerAddressRepository addressRepository;
    private final UserRepository userRepository;

    public CustomerAddressService(CustomerAddressRepository addressRepository, UserRepository userRepository) {
        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
    }

    /**
     * Lists all saved delivery addresses for the authenticated customer.
     */
    @Transactional(readOnly = true)
    public List<CustomerAddressResponse> getCustomerAddresses(String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);
        return addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(user.getId())
                .stream()
                .map(CustomerAddressResponse::fromEntity)
                .toList();
    }

    /**
     * Gets a single saved address by ID enforcing customer ownership.
     */
    @Transactional(readOnly = true)
    public CustomerAddressResponse getCustomerAddress(Long id, String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);
        CustomerAddress address = addressRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new AddressNotFoundException(id));
        return CustomerAddressResponse.fromEntity(address);
    }

    /**
     * Saves a new delivery address for the authenticated customer.
     * Enforces the maximum 10 addresses limit.
     * Automatically sets as default if this is the customer's first address or requested.
     */
    @Transactional
    public CustomerAddressResponse createAddress(CreateAddressRequest request, String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);

        long count = addressRepository.countByUserId(user.getId());
        if (count >= MAX_SAVED_ADDRESSES_PER_USER) {
            throw new MaxSavedAddressesException();
        }

        boolean makeDefault = (count == 0) || Boolean.TRUE.equals(request.isDefault());
        if (makeDefault) {
            addressRepository.clearDefaultAddresses(user.getId());
        }

        String phone = normalizePhone(request.recipientPhone());

        CustomerAddress address = new CustomerAddress(
                user,
                request.label().trim(),
                request.recipientName().trim(),
                phone,
                request.addressLine1().trim(),
                request.addressLine2() != null ? request.addressLine2().trim() : null,
                request.landmark() != null ? request.landmark().trim() : null,
                request.city().trim(),
                request.state().trim(),
                request.pincode().trim(),
                makeDefault
        );

        CustomerAddress saved = addressRepository.save(address);
        return CustomerAddressResponse.fromEntity(saved);
    }

    /**
     * Updates an existing saved address enforcing customer ownership.
     * Atomically coordinates the default status rule.
     */
    @Transactional
    public CustomerAddressResponse updateAddress(Long id, UpdateAddressRequest request, String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);
        CustomerAddress address = addressRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new AddressNotFoundException(id));

        boolean requestedDefault = Boolean.TRUE.equals(request.isDefault());
        if (requestedDefault && !Boolean.TRUE.equals(address.getIsDefault())) {
            addressRepository.clearDefaultAddresses(user.getId());
            address.setIsDefault(true);
        } else if (!requestedDefault && Boolean.TRUE.equals(address.getIsDefault())) {
            // If the user unchecks default on their current default address,
            // check if other addresses exist to promote one, or keep this one default if only 1 exists
            long count = addressRepository.countByUserId(user.getId());
            if (count > 1) {
                address.setIsDefault(false);
                addressRepository.findFirstByUserIdOrderByCreatedAtDesc(user.getId())
                        .ifPresent(other -> {
                            if (!other.getId().equals(address.getId())) {
                                other.setIsDefault(true);
                                addressRepository.save(other);
                            }
                        });
            } else {
                // If only 1 address exists, it must remain default
                address.setIsDefault(true);
            }
        }

        address.setLabel(request.label().trim());
        address.setRecipientName(request.recipientName().trim());
        address.setRecipientPhone(normalizePhone(request.recipientPhone()));
        address.setAddressLine1(request.addressLine1().trim());
        address.setAddressLine2(request.addressLine2() != null ? request.addressLine2().trim() : null);
        address.setLandmark(request.landmark() != null ? request.landmark().trim() : null);
        address.setCity(request.city().trim());
        address.setState(request.state().trim());
        address.setPincode(request.pincode().trim());

        CustomerAddress updated = addressRepository.save(address);
        return CustomerAddressResponse.fromEntity(updated);
    }

    /**
     * Atomically marks the specified address as the customer's default address.
     */
    @Transactional
    public CustomerAddressResponse setDefaultAddress(Long id, String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);
        CustomerAddress address = addressRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new AddressNotFoundException(id));

        addressRepository.clearDefaultAddresses(user.getId());
        address.setIsDefault(true);
        CustomerAddress saved = addressRepository.save(address);
        return CustomerAddressResponse.fromEntity(saved);
    }

    /**
     * Deletes a saved address enforcing customer ownership.
     * If the deleted address was default and another address exists, promotes another address to default.
     */
    @Transactional
    public void deleteAddress(Long id, String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);
        CustomerAddress address = addressRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new AddressNotFoundException(id));

        boolean wasDefault = Boolean.TRUE.equals(address.getIsDefault());
        addressRepository.delete(address);
        addressRepository.flush();

        if (wasDefault) {
            addressRepository.findFirstByUserIdOrderByCreatedAtDesc(user.getId())
                    .ifPresent(replacement -> {
                        replacement.setIsDefault(true);
                        addressRepository.save(replacement);
                    });
        }
    }

    private User resolveAuthenticatedUser(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new BadCredentialsException("User is not authenticated.");
        }
        return userRepository.findByEmailIgnoreCase(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new BadCredentialsException("Authenticated user not found in database."));
    }

    private String normalizePhone(String phone) {
        if (phone == null) {
            return "";
        }
        String trimmed = phone.trim();
        if (trimmed.startsWith("+91")) {
            trimmed = trimmed.substring(3).trim();
        }
        return trimmed;
    }
}

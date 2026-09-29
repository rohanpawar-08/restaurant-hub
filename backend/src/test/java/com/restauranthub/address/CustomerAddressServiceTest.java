package com.restauranthub.address;

import com.restauranthub.address.dto.CreateAddressRequest;
import com.restauranthub.address.dto.CustomerAddressResponse;
import com.restauranthub.address.dto.UpdateAddressRequest;
import com.restauranthub.address.exception.AddressNotFoundException;
import com.restauranthub.address.exception.MaxSavedAddressesException;
import com.restauranthub.user.User;
import com.restauranthub.user.UserRepository;
import com.restauranthub.user.UserRole;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerAddressServiceTest {

    @Mock
    private CustomerAddressRepository addressRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomerAddressService addressService;

    private User testUser;
    private CustomerAddress address1;
    private CustomerAddress address2;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(10L);
        testUser.setEmail("customer@example.com");
        testUser.setFullName("Rohan Pawar");
        testUser.setPhone("9876543210");
        testUser.setRole(UserRole.CUSTOMER);

        address1 = new CustomerAddress(
                testUser, "Home", "Rohan Pawar", "9876543210",
                "Flat 101, Green Apts", "Near Park", "Opp Metro",
                "Pune", "Maharashtra", "411001", true
        );
        address1.setId(101L);

        address2 = new CustomerAddress(
                testUser, "Work", "Rohan Office", "9876543210",
                "Tech Park, Tower 2", "Hinjawadi", "Phase 1",
                "Pune", "Maharashtra", "411057", false
        );
        address2.setId(102L);
    }

    @Test
    @DisplayName("createAddress: First address automatically becomes default")
    void firstAddressAutomaticallyBecomesDefault() {
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.countByUserId(10L)).thenReturn(0L);
        when(addressRepository.save(any(CustomerAddress.class))).thenAnswer(inv -> {
            CustomerAddress a = inv.getArgument(0);
            a.setId(101L);
            return a;
        });

        CreateAddressRequest request = new CreateAddressRequest(
                "Home", "Rohan Pawar", "9876543210",
                "Flat 101, Green Apts", null, null,
                "Pune", "Maharashtra", "411001", false // user passed false, but it's first!
        );

        CustomerAddressResponse response = addressService.createAddress(request, "customer@example.com");

        assertNotNull(response);
        assertTrue(response.isDefault(), "First saved address must automatically be marked as default");
        verify(addressRepository).clearDefaultAddresses(10L);
    }

    @Test
    @DisplayName("createAddress: Second address without isDefault stays non-default")
    void secondAddressWithoutDefaultStaysFalse() {
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.countByUserId(10L)).thenReturn(1L);
        when(addressRepository.save(any(CustomerAddress.class))).thenAnswer(inv -> {
            CustomerAddress a = inv.getArgument(0);
            a.setId(102L);
            return a;
        });

        CreateAddressRequest request = new CreateAddressRequest(
                "Work", "Rohan Pawar", "9876543210",
                "Tech Park", null, null,
                "Pune", "Maharashtra", "411057", false
        );

        CustomerAddressResponse response = addressService.createAddress(request, "customer@example.com");

        assertNotNull(response);
        assertFalse(response.isDefault());
        verify(addressRepository, never()).clearDefaultAddresses(10L);
    }

    @Test
    @DisplayName("createAddress: Second address with isDefault clears previous defaults")
    void secondAddressWithDefaultClearsPreviousDefaults() {
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.countByUserId(10L)).thenReturn(1L);
        when(addressRepository.save(any(CustomerAddress.class))).thenAnswer(inv -> {
            CustomerAddress a = inv.getArgument(0);
            a.setId(102L);
            return a;
        });

        CreateAddressRequest request = new CreateAddressRequest(
                "Work", "Rohan Pawar", "+919876543210",
                "Tech Park", null, null,
                "Pune", "Maharashtra", "411057", true
        );

        CustomerAddressResponse response = addressService.createAddress(request, "customer@example.com");

        assertNotNull(response);
        assertTrue(response.isDefault());
        assertEquals("9876543210", response.recipientPhone(), "Phone should be normalized without +91");
        verify(addressRepository).clearDefaultAddresses(10L);
    }

    @Test
    @DisplayName("createAddress: Throws MaxSavedAddressesException when user already has 10 addresses")
    void throwsMaxSavedAddressesExceptionWhenLimitReached() {
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.countByUserId(10L)).thenReturn(10L);

        CreateAddressRequest request = new CreateAddressRequest(
                "Other", "Rohan Pawar", "9876543210",
                "Address line", null, null,
                "Pune", "Maharashtra", "411001", false
        );

        assertThrows(MaxSavedAddressesException.class, () ->
                addressService.createAddress(request, "customer@example.com")
        );
        verify(addressRepository, never()).save(any());
    }

    @Test
    @DisplayName("setDefaultAddress: Unsets previous defaults and sets requested address to true")
    void setDefaultAddressAtomicallySwitchesDefault() {
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.findByIdAndUserId(102L, 10L)).thenReturn(Optional.of(address2));
        when(addressRepository.save(any(CustomerAddress.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomerAddressResponse response = addressService.setDefaultAddress(102L, "customer@example.com");

        assertNotNull(response);
        assertTrue(response.isDefault());
        verify(addressRepository).clearDefaultAddresses(10L);
        verify(addressRepository).save(address2);
    }

    @Test
    @DisplayName("updateAddress: Changing to default unsets previous default")
    void updateAddressToDefaultClearsOthers() {
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.findByIdAndUserId(102L, 10L)).thenReturn(Optional.of(address2));
        when(addressRepository.save(any(CustomerAddress.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateAddressRequest request = new UpdateAddressRequest(
                "Work Updated", "Rohan P", "9876543210",
                "Tech Park Updated", null, null,
                "Pune", "Maharashtra", "411057", true
        );

        CustomerAddressResponse response = addressService.updateAddress(102L, request, "customer@example.com");

        assertNotNull(response);
        assertTrue(response.isDefault());
        assertEquals("Work Updated", response.label());
        verify(addressRepository).clearDefaultAddresses(10L);
    }

    @Test
    @DisplayName("deleteAddress: Deleting default address promotes another existing address to default")
    void deleteDefaultAddressPromotesAnotherAddress() {
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.findByIdAndUserId(101L, 10L)).thenReturn(Optional.of(address1));
        when(addressRepository.findFirstByUserIdOrderByCreatedAtDesc(10L)).thenReturn(Optional.of(address2));

        addressService.deleteAddress(101L, "customer@example.com");

        verify(addressRepository).delete(address1);
        verify(addressRepository).flush();
        assertTrue(address2.getIsDefault(), "Remaining address should be promoted to default");
        verify(addressRepository).save(address2);
    }

    @Test
    @DisplayName("deleteAddress: Deleting non-default address does not promote")
    void deleteNonDefaultAddressDoesNotPromote() {
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.findByIdAndUserId(102L, 10L)).thenReturn(Optional.of(address2));

        addressService.deleteAddress(102L, "customer@example.com");

        verify(addressRepository).delete(address2);
        verify(addressRepository, never()).findFirstByUserIdOrderByCreatedAtDesc(any());
    }

    @Test
    @DisplayName("deleteAddress: Deleting the only address leaves no addresses and no promotion error")
    void deleteOnlyAddressLeavesNoAddresses() {
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.findByIdAndUserId(101L, 10L)).thenReturn(Optional.of(address1));
        when(addressRepository.findFirstByUserIdOrderByCreatedAtDesc(10L)).thenReturn(Optional.empty());

        addressService.deleteAddress(101L, "customer@example.com");

        verify(addressRepository).delete(address1);
        verify(addressRepository, never()).save(any());
    }

    @Test
    @DisplayName("cross-customer: getCustomerAddress throws AddressNotFoundException if address not owned by user")
    void crossCustomerAccessThrowsAddressNotFoundException() {
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(testUser));
        when(addressRepository.findByIdAndUserId(999L, 10L)).thenReturn(Optional.empty());

        assertThrows(AddressNotFoundException.class, () ->
                addressService.getCustomerAddress(999L, "customer@example.com")
        );
    }
}

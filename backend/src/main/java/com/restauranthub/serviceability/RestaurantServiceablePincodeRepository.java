package com.restauranthub.serviceability;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA Repository for managing serviceable PIN codes.
 */
@Repository
public interface RestaurantServiceablePincodeRepository extends JpaRepository<RestaurantServiceablePincode, Long> {

    Optional<RestaurantServiceablePincode> findByPincode(String pincode);

    boolean existsByPincode(String pincode);

    boolean existsByPincodeAndActiveTrue(String pincode);

    List<RestaurantServiceablePincode> findAllByOrderByPincodeAsc();
}

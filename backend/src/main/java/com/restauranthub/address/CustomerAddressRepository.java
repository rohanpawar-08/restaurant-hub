package com.restauranthub.address;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CustomerAddressRepository extends JpaRepository<CustomerAddress, Long> {

    /**
     * Finds all saved addresses for a given user, ordered with default first, then newest.
     */
    List<CustomerAddress> findByUserIdOrderByIsDefaultDescCreatedAtDesc(Long userId);

    /**
     * Securely fetches an address enforcing user ownership.
     */
    Optional<CustomerAddress> findByIdAndUserId(Long id, Long userId);

    /**
     * Counts how many addresses the user currently has saved (limit is 10).
     */
    long countByUserId(Long userId);

    /**
     * Finds the first available address for a user (to assign as replacement default).
     */
    Optional<CustomerAddress> findFirstByUserIdOrderByCreatedAtDesc(Long userId);

    /**
     * Atomically clears the isDefault flag on all addresses belonging to the user.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE CustomerAddress a SET a.isDefault = false WHERE a.user.id = :userId")
    void clearDefaultAddresses(@Param("userId") Long userId);
}

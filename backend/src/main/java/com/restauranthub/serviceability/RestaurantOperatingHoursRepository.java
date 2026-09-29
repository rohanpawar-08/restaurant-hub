package com.restauranthub.serviceability;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA Repository for managing weekly restaurant operating hours.
 */
@Repository
public interface RestaurantOperatingHoursRepository extends JpaRepository<RestaurantOperatingHour, Long> {

    Optional<RestaurantOperatingHour> findByDayOfWeek(DayOfWeek dayOfWeek);

    List<RestaurantOperatingHour> findAllByOrderByDayOfWeekAsc();
}

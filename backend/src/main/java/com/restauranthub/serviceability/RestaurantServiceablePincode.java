package com.restauranthub.serviceability;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entity representing a serviceable postal PIN code for delivery fulfillment.
 * Mapped to the 'restaurant_serviceable_pincodes' table in MySQL.
 */
@Entity
@Table(name = "restaurant_serviceable_pincodes")
public class RestaurantServiceablePincode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "pincode", nullable = false, unique = true, length = 6)
    private String pincode;

    @Column(name = "active", nullable = false)
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public RestaurantServiceablePincode() {
    }

    public RestaurantServiceablePincode(String pincode, Boolean active) {
        this.pincode = pincode;
        this.active = active != null ? active : true;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPincode() {
        return pincode;
    }

    public void setPincode(String pincode) {
        this.pincode = pincode;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RestaurantServiceablePincode that = (RestaurantServiceablePincode) o;
        return Objects.equals(id, that.id) || Objects.equals(pincode, that.pincode);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pincode);
    }

    @Override
    public String toString() {
        return "RestaurantServiceablePincode{" +
                "id=" + id +
                ", pincode='" + pincode + '\'' +
                ", active=" + active +
                '}';
    }
}

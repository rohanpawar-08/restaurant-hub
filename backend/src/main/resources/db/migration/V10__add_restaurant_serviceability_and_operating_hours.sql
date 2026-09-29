-- =====================================================================
-- RestaurantHub Flyway Migration V10
-- Description: Add restaurant serviceability (serviceable PIN codes),
--              weekly operating hours with overnight schedule support,
--              minimum order amount, and restaurant timezone.
-- =====================================================================

-- 1. Add minimum_order_amount and timezone to singleton restaurant_settings table
ALTER TABLE restaurant_settings
    ADD COLUMN minimum_order_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00 AFTER free_delivery_threshold,
    ADD COLUMN timezone VARCHAR(50) NOT NULL DEFAULT 'Asia/Kolkata' AFTER closing_time;

-- 2. Create restaurant_serviceable_pincodes table
CREATE TABLE IF NOT EXISTS restaurant_serviceable_pincodes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    pincode VARCHAR(6) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_serviceable_pincodes_pincode UNIQUE (pincode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_serviceable_pincodes_active ON restaurant_serviceable_pincodes (active);

-- 3. Create restaurant_operating_hours table
CREATE TABLE IF NOT EXISTS restaurant_operating_hours (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    day_of_week VARCHAR(15) NOT NULL,
    open_time TIME NULL,
    close_time TIME NULL,
    closed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_operating_hours_day_of_week UNIQUE (day_of_week)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Seed initial serviceable PIN codes (including restaurant pin 400001 and pilot pin 416001)
INSERT INTO restaurant_serviceable_pincodes (pincode, active)
VALUES
    ('400001', TRUE),
    ('416001', TRUE);

-- 5. Seed default operating hours for all 7 days (09:00:00 to 23:00:00, closed = FALSE)
INSERT INTO restaurant_operating_hours (day_of_week, open_time, close_time, closed)
VALUES
    ('MONDAY', '09:00:00', '23:00:00', FALSE),
    ('TUESDAY', '09:00:00', '23:00:00', FALSE),
    ('WEDNESDAY', '09:00:00', '23:00:00', FALSE),
    ('THURSDAY', '09:00:00', '23:00:00', FALSE),
    ('FRIDAY', '09:00:00', '23:00:00', FALSE),
    ('SATURDAY', '09:00:00', '23:00:00', FALSE),
    ('SUNDAY', '09:00:00', '23:00:00', FALSE);

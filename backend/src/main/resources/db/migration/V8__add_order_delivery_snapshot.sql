-- =====================================================================
-- RestaurantHub Flyway Migration V8
-- Description: Add order number and immutable delivery snapshot fields to orders table
-- Backward-Compatible: Preserves existing legacy orders and allows null snapshot fields for legacy data
-- =====================================================================

-- 1. Add order_number and delivery snapshot columns
ALTER TABLE orders
    ADD COLUMN order_number VARCHAR(40) NULL AFTER id,
    ADD COLUMN recipient_name VARCHAR(120) NULL AFTER total,
    ADD COLUMN recipient_phone VARCHAR(15) NULL AFTER recipient_name,
    ADD COLUMN landmark VARCHAR(150) NULL AFTER address_line2,
    ADD COLUMN pincode VARCHAR(6) NULL AFTER state;

-- 2. Backfill legacy records if any exist in the database
UPDATE orders
SET order_number = CONCAT('LEGACY-ORD-', id)
WHERE order_number IS NULL;

UPDATE orders
SET recipient_name = customer_name
WHERE recipient_name IS NULL AND customer_name IS NOT NULL;

UPDATE orders
SET recipient_phone = customer_phone
WHERE recipient_phone IS NULL AND customer_phone IS NOT NULL;

UPDATE orders
SET pincode = LEFT(postal_code, 6)
WHERE pincode IS NULL AND postal_code IS NOT NULL;

-- 3. Enforce NOT NULL and UNIQUE on order_number for all subsequent data
ALTER TABLE orders
    MODIFY COLUMN order_number VARCHAR(40) NOT NULL;

ALTER TABLE orders
    ADD CONSTRAINT uk_orders_order_number UNIQUE (order_number);

-- 4. Ensure legacy columns are nullable so they do not block modern application workflows
ALTER TABLE orders
    MODIFY COLUMN customer_name VARCHAR(150) NULL,
    MODIFY COLUMN customer_email VARCHAR(255) NULL,
    MODIFY COLUMN customer_phone VARCHAR(20) NULL,
    MODIFY COLUMN postal_code VARCHAR(20) NULL,
    MODIFY COLUMN address_line1 VARCHAR(255) NULL,
    MODIFY COLUMN city VARCHAR(100) NULL,
    MODIFY COLUMN state VARCHAR(100) NULL;

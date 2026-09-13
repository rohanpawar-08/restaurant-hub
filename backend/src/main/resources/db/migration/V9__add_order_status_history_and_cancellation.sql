-- =====================================================================
-- RestaurantHub Flyway Migration V9
-- Description: Add order status history auditing, operational timestamps,
--              cancellation metadata, admin note, and optimistic locking version.
-- =====================================================================

-- 1. Add optimistic locking, operational timestamps, cancellation metadata, and admin note to orders table
ALTER TABLE orders
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN admin_note VARCHAR(1000) NULL,
    ADD COLUMN cancellation_reason VARCHAR(500) NULL,
    ADD COLUMN cancelled_at TIMESTAMP NULL,
    ADD COLUMN cancelled_by_user_id BIGINT NULL,
    ADD COLUMN cancelled_by_role VARCHAR(50) NULL,
    ADD COLUMN confirmed_at TIMESTAMP NULL,
    ADD COLUMN preparing_at TIMESTAMP NULL,
    ADD COLUMN ready_at TIMESTAMP NULL,
    ADD COLUMN out_for_delivery_at TIMESTAMP NULL,
    ADD COLUMN delivered_at TIMESTAMP NULL;

-- 2. Foreign key for cancelled_by_user_id (ON DELETE SET NULL so historical cancellation audit remains)
ALTER TABLE orders
    ADD CONSTRAINT fk_orders_cancelled_by_user FOREIGN KEY (cancelled_by_user_id)
        REFERENCES users (id) ON DELETE SET NULL ON UPDATE CASCADE;

-- 3. Create immutable order_status_history table
CREATE TABLE IF NOT EXISTS order_status_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    from_status VARCHAR(50) NULL,
    to_status VARCHAR(50) NOT NULL,
    changed_by_user_id BIGINT NULL,
    changed_by_role VARCHAR(50) NOT NULL,
    note VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_osh_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_osh_user FOREIGN KEY (changed_by_user_id) REFERENCES users (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_osh_order_id ON order_status_history (order_id);
CREATE INDEX idx_osh_created_at ON order_status_history (created_at);

-- 4. Backfill legacy records:
-- Set confirmed_at to order's created_at for all existing orders
UPDATE orders
SET confirmed_at = created_at
WHERE confirmed_at IS NULL;

-- Set delivered_at for orders already in DELIVERED status
UPDATE orders
SET delivered_at = created_at
WHERE status = 'DELIVERED' AND delivered_at IS NULL;

-- Set cancelled_at for orders already in CANCELLED status
UPDATE orders
SET cancelled_at = created_at
WHERE status = 'CANCELLED' AND cancelled_at IS NULL;

-- Insert a safe initial synthetic history entry for each legacy order
INSERT INTO order_status_history (order_id, from_status, to_status, changed_by_user_id, changed_by_role, note, created_at)
SELECT id, NULL, status, user_id, 'SYSTEM', 'Legacy order history initialized', created_at
FROM orders;

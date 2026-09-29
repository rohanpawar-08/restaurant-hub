-- =====================================================================
-- RestaurantHub Flyway Migration V12
-- Description: Add composite indexes for efficient analytics/reporting
--              queries that filter by status AND date range.
-- =====================================================================

-- Composite index for dashboard and sales report queries that filter
-- orders by status and created_at date range (e.g., "DELIVERED orders today").
CREATE INDEX idx_orders_status_created_at ON orders (status, created_at);

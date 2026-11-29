-- ==============================================================================
-- Migration: V13__cleanup_test_categories_and_reassign_menu_items.sql
-- Description: Ensure 'Starters' category exists, safely deactivate test
--              category 'csrf-check', and reassign misplaced menu items.
-- ==============================================================================

-- 1. Ensure 'Starters' category exists
INSERT INTO categories (name, slug, active)
SELECT 'Starters', 'starters', TRUE
WHERE NOT EXISTS (
    SELECT 1
    FROM categories
    WHERE slug = 'starters'
);

-- 2. Deactivate test category without deleting its record
UPDATE categories
SET active = FALSE
WHERE slug = 'csrf-check';

-- 3. Reassign Smoky BBQ Glazed Wings to Starters
UPDATE foods
SET category_id = (
    SELECT id
    FROM categories
    WHERE slug = 'starters'
)
WHERE name = 'Smoky BBQ Glazed Wings'
  AND EXISTS (
      SELECT 1
      FROM categories
      WHERE slug = 'starters'
  );

-- 4. Reassign Crispy Paneer Tikka Wrap to Starters
UPDATE foods
SET category_id = (
    SELECT id
    FROM categories
    WHERE slug = 'starters'
)
WHERE name = 'Crispy Paneer Tikka Wrap'
  AND EXISTS (
      SELECT 1
      FROM categories
      WHERE slug = 'starters'
  );
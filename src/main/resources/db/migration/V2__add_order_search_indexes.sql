-- Composite B-Tree indexes tailored to temple counter order search patterns and stable (created_at DESC, id DESC) sort order.
-- Prevents full table scans as orders scale to hundreds of thousands of rows.

CREATE INDEX idx_orders_temple_date_status_sort
    ON orders (temple_id, offering_date, status, created_at DESC, id DESC);

CREATE INDEX idx_orders_temple_status_sort
    ON orders (temple_id, status, created_at DESC, id DESC);

CREATE INDEX idx_orders_temple_phone_sort
    ON orders (temple_id, devotee_phone, created_at DESC, id DESC);

CREATE INDEX idx_orders_temple_sort
    ON orders (temple_id, created_at DESC, id DESC);

-- Supports single-query batch loading of order items for a page of orders (eliminates N+1 and full table scans).
CREATE INDEX idx_order_items_order_id
    ON order_items (order_id);

-- Supports active offering catalogue lookups per temple.
CREATE INDEX idx_offerings_temple_active
    ON offerings (temple_id, active);

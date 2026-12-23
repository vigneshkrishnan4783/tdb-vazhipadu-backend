ALTER TABLE orders
    ADD COLUMN cancelled_at TIMESTAMP WITH TIME ZONE NULL;

ALTER TABLE orders
    ADD COLUMN cancellation_reason VARCHAR(250) NULL;

-- SARGable composite index supporting IST daily collection queries over half-open UTC [start, end) windows.
CREATE INDEX idx_orders_temple_status_created
    ON orders (temple_id, status, created_at);

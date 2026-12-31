CREATE TABLE stock_movements (
    id UUID PRIMARY KEY,
    product_id UUID NOT NULL REFERENCES products(id),
    movement_type VARCHAR(40) NOT NULL,
    quantity_delta INTEGER NOT NULL CHECK (quantity_delta <> 0),
    reason VARCHAR(300) NOT NULL,
    reference VARCHAR(100),
    recorded_by VARCHAR(180) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_stock_movements_created_at ON stock_movements(created_at DESC);
CREATE INDEX idx_stock_movements_product_id ON stock_movements(product_id);

INSERT INTO stock_movements (id, product_id, movement_type, quantity_delta, reason, recorded_by, created_at)
SELECT gen_random_uuid(), id, 'OPENING_STOCK', quantity_on_hand, 'Opening balance captured during stock movement migration', 'system-migration', CURRENT_TIMESTAMP
FROM products WHERE quantity_on_hand > 0;

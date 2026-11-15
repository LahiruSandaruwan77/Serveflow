-- =====================================================================
-- Serveflow - V2: tighter relationship integrity (review findings)
--
-- 1. Order items can only reference menu items of the order's restaurant.
-- 2. Refunds can only reference a payment of the same order.
-- 3. Order item modifiers record their group and must match it, and the
--    option must belong to the ordered item's restaurant.
--    (Assignment of the group to the item, active flags and min/max are
--    enforced by the ordering service: BR-030 and its tests.)
--
-- Written to be safe on databases that already contain rows: new columns
-- are added nullable, backfilled, then made NOT NULL.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. Restaurant consistency for orders and order items
-- ---------------------------------------------------------------------

ALTER TABLE orders ADD COLUMN restaurant_id uuid;

UPDATE orders o
SET restaurant_id = b.restaurant_id
FROM branches b
WHERE b.id = o.branch_id;

ALTER TABLE orders
    ALTER COLUMN restaurant_id SET NOT NULL,
    -- the order's restaurant must be its branch's restaurant
    ADD CONSTRAINT fk_orders_branch_restaurant
        FOREIGN KEY (restaurant_id, branch_id) REFERENCES branches (restaurant_id, id),
    ADD CONSTRAINT uq_orders_restaurant_id UNIQUE (restaurant_id, id);

CREATE INDEX ix_orders_restaurant_date ON orders (tenant_id, restaurant_id, business_date DESC);

ALTER TABLE order_items ADD COLUMN restaurant_id uuid;

UPDATE order_items oi
SET restaurant_id = o.restaurant_id
FROM orders o
WHERE o.id = oi.order_id;

ALTER TABLE order_items
    ALTER COLUMN restaurant_id SET NOT NULL,
    ADD CONSTRAINT fk_order_items_order_restaurant
        FOREIGN KEY (restaurant_id, order_id) REFERENCES orders (restaurant_id, id),
    -- replaces the tenant-only FK: the item must belong to the order's restaurant
    ADD CONSTRAINT fk_order_items_menu_item_restaurant
        FOREIGN KEY (restaurant_id, menu_item_id) REFERENCES menu_items (restaurant_id, id),
    -- lets order_item_modifiers check the item they belong to
    ADD CONSTRAINT uq_order_items_item_restaurant UNIQUE (id, restaurant_id);

ALTER TABLE order_items DROP CONSTRAINT fk_order_items_menu_item;

-- ---------------------------------------------------------------------
-- 2. Refunds reference a payment of the same order
-- ---------------------------------------------------------------------

ALTER TABLE payments
    ADD CONSTRAINT uq_payments_order_id UNIQUE (order_id, id),
    ADD CONSTRAINT fk_payments_refunded_same_order
        FOREIGN KEY (order_id, refunded_payment_id) REFERENCES payments (order_id, id),
    -- a payment cannot refund itself
    ADD CONSTRAINT ck_payments_not_self_refund CHECK (refunded_payment_id IS DISTINCT FROM id);

-- The tenant-level refund FK is now implied by the same-order FK.
ALTER TABLE payments DROP CONSTRAINT fk_payments_refunded;

-- ---------------------------------------------------------------------
-- 3. Order item modifiers: option belongs to the recorded group, and the
--    group belongs to the ordered item's restaurant
-- ---------------------------------------------------------------------

ALTER TABLE modifier_options
    ADD CONSTRAINT uq_modifier_options_group_id UNIQUE (modifier_group_id, id);

ALTER TABLE order_item_modifiers
    ADD COLUMN restaurant_id uuid,
    ADD COLUMN modifier_group_id uuid;

UPDATE order_item_modifiers m
SET restaurant_id = oi.restaurant_id,
    modifier_group_id = mo.modifier_group_id
FROM order_items oi, modifier_options mo
WHERE oi.id = m.order_item_id
  AND mo.id = m.modifier_option_id;

ALTER TABLE order_item_modifiers
    ALTER COLUMN restaurant_id SET NOT NULL,
    ALTER COLUMN modifier_group_id SET NOT NULL,
    ADD CONSTRAINT fk_order_item_modifiers_item_restaurant
        FOREIGN KEY (order_item_id, restaurant_id) REFERENCES order_items (id, restaurant_id),
    ADD CONSTRAINT fk_order_item_modifiers_group_restaurant
        FOREIGN KEY (restaurant_id, modifier_group_id) REFERENCES modifier_groups (restaurant_id, id),
    ADD CONSTRAINT fk_order_item_modifiers_option_group
        FOREIGN KEY (modifier_group_id, modifier_option_id) REFERENCES modifier_options (modifier_group_id, id),
    -- an option can be selected at most once per order item
    ADD CONSTRAINT uq_order_item_modifiers_option UNIQUE (order_item_id, modifier_option_id);

-- ---------------------------------------------------------------------
-- 4. Invitations: lookup support for the expire-and-replace flow (BR-036)
-- ---------------------------------------------------------------------

CREATE INDEX ix_user_invitations_pending_expiry
    ON user_invitations (expires_at) WHERE status = 'PENDING';

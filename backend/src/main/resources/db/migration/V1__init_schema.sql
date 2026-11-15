-- =====================================================================
-- Serveflow - V1 initial schema
-- Source of truth: docs/srs/Serveflow_SRS.md (Section 8) and docs/erd/erd.mmd
--
-- Conventions
--  * Every tenant-owned table has tenant_id and UNIQUE (tenant_id, id).
--  * Children reference parents with composite (tenant_id, parent_id) FKs,
--    so a row can never point at another tenant's data (BR-001 / ADR-01).
--  * Menu tables also use (restaurant_id, ...) FKs so items, categories,
--    modifier groups and branches always belong to the same restaurant.
--  * Money NUMERIC(12,2), rates NUMERIC(5,4) (ADR-06).
--  * Timestamps are timestamptz, stored in UTC (ADR-07).
--  * Business records are never physically deleted (BR-016), so FKs use
--    the default ON DELETE RESTRICT/NO ACTION unless noted.
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS citext;

-- ---------------------------------------------------------------------
-- Identity & tenancy
-- ---------------------------------------------------------------------

CREATE TABLE tenants (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    name            varchar(150) NOT NULL,
    slug            varchar(60)  NOT NULL,
    status          varchar(20)  NOT NULL DEFAULT 'ACTIVE',
    currency_code   char(3)      NOT NULL DEFAULT 'LKR',
    timezone        varchar(64)  NOT NULL DEFAULT 'Asia/Colombo',
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_tenants_slug UNIQUE (slug),
    CONSTRAINT ck_tenants_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_tenants_status CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    CONSTRAINT ck_tenants_currency CHECK (currency_code ~ '^[A-Z]{3}$')
);

CREATE TABLE users (
    id                    uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    email                 citext       NOT NULL,
    password_hash         varchar(255) NOT NULL,
    full_name             varchar(150) NOT NULL,
    phone                 varchar(30),
    platform_role         varchar(20)  NOT NULL DEFAULT 'NONE',
    status                varchar(20)  NOT NULL DEFAULT 'ACTIVE',
    must_change_password  boolean      NOT NULL DEFAULT false,
    last_login_at         timestamptz,
    created_at            timestamptz  NOT NULL DEFAULT now(),
    updated_at            timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_platform_role CHECK (platform_role IN ('NONE', 'SUPER_ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE TABLE refresh_tokens (
    id          uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  varchar(128) NOT NULL,
    family_id   uuid         NOT NULL,
    expires_at  timestamptz  NOT NULL,
    revoked_at  timestamptz,
    user_agent  varchar(255),
    created_at  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash)
);
CREATE INDEX ix_refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX ix_refresh_tokens_family ON refresh_tokens (family_id);

CREATE TABLE tenant_memberships (
    id            uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     uuid        NOT NULL REFERENCES tenants (id),
    user_id       uuid        NOT NULL REFERENCES users (id),
    role          varchar(20) NOT NULL,
    all_branches  boolean     NOT NULL DEFAULT false,
    status        varchar(20) NOT NULL DEFAULT 'ACTIVE',
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_tenant_memberships_tenant_user UNIQUE (tenant_id, user_id),
    CONSTRAINT uq_tenant_memberships_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT ck_tenant_memberships_role CHECK (role IN ('OWNER', 'MANAGER', 'CASHIER', 'KITCHEN_STAFF')),
    CONSTRAINT ck_tenant_memberships_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    -- BR-004: owners always have every branch
    CONSTRAINT ck_tenant_memberships_owner_all CHECK (role <> 'OWNER' OR all_branches)
);
CREATE INDEX ix_tenant_memberships_user ON tenant_memberships (user_id);

CREATE TABLE restaurants (
    id           uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    uuid         NOT NULL REFERENCES tenants (id),
    name         varchar(150) NOT NULL,
    description  text,
    logo_url     varchar(500),
    status       varchar(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_restaurants_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT ck_restaurants_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE TABLE branches (
    id                   uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id            uuid         NOT NULL,
    restaurant_id        uuid         NOT NULL,
    name                 varchar(150) NOT NULL,
    code                 varchar(20)  NOT NULL,
    address              varchar(300),
    phone                varchar(30),
    email                citext,
    timezone             varchar(64)  NOT NULL,
    service_charge_rate  numeric(5,4) NOT NULL DEFAULT 0,
    tax_rate             numeric(5,4) NOT NULL DEFAULT 0,
    qr_ordering_enabled  boolean      NOT NULL DEFAULT true,
    qr_auto_accept       boolean      NOT NULL DEFAULT false,
    status               varchar(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at           timestamptz  NOT NULL DEFAULT now(),
    updated_at           timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT fk_branches_restaurant FOREIGN KEY (tenant_id, restaurant_id) REFERENCES restaurants (tenant_id, id),
    CONSTRAINT uq_branches_tenant_code UNIQUE (tenant_id, code),
    CONSTRAINT uq_branches_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT uq_branches_restaurant_id UNIQUE (restaurant_id, id),
    CONSTRAINT ck_branches_code CHECK (code ~ '^[A-Z0-9-]{2,20}$'),
    CONSTRAINT ck_branches_service_charge_rate CHECK (service_charge_rate BETWEEN 0 AND 1),
    CONSTRAINT ck_branches_tax_rate CHECK (tax_rate BETWEEN 0 AND 1),
    CONSTRAINT ck_branches_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE TABLE branch_memberships (
    id             uuid NOT NULL PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL,
    membership_id  uuid NOT NULL,
    branch_id      uuid NOT NULL,
    CONSTRAINT fk_branch_memberships_membership FOREIGN KEY (tenant_id, membership_id)
        REFERENCES tenant_memberships (tenant_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_branch_memberships_branch FOREIGN KEY (tenant_id, branch_id)
        REFERENCES branches (tenant_id, id),
    CONSTRAINT uq_branch_memberships UNIQUE (membership_id, branch_id)
);
CREATE INDEX ix_branch_memberships_branch ON branch_memberships (branch_id);

CREATE TABLE user_invitations (
    id            uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     uuid         NOT NULL REFERENCES tenants (id),
    email         citext       NOT NULL,
    role          varchar(20)  NOT NULL,
    all_branches  boolean      NOT NULL DEFAULT false,
    branch_ids    jsonb        NOT NULL DEFAULT '[]'::jsonb,
    token_hash    varchar(128) NOT NULL,
    invited_by    uuid         NOT NULL REFERENCES users (id),
    status        varchar(20)  NOT NULL DEFAULT 'PENDING',
    expires_at    timestamptz  NOT NULL,
    accepted_at   timestamptz,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_user_invitations_token UNIQUE (token_hash),
    CONSTRAINT ck_user_invitations_role CHECK (role IN ('OWNER', 'MANAGER', 'CASHIER', 'KITCHEN_STAFF')),
    CONSTRAINT ck_user_invitations_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REVOKED', 'EXPIRED')),
    CONSTRAINT ck_user_invitations_branch_ids CHECK (jsonb_typeof(branch_ids) = 'array')
);
-- one open invitation per email per tenant
CREATE UNIQUE INDEX uq_user_invitations_pending
    ON user_invitations (tenant_id, email) WHERE status = 'PENDING';

-- ---------------------------------------------------------------------
-- Menu
-- ---------------------------------------------------------------------

CREATE TABLE menu_categories (
    id             uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid         NOT NULL,
    restaurant_id  uuid         NOT NULL,
    name           varchar(100) NOT NULL,
    display_order  integer      NOT NULL DEFAULT 0,
    is_active      boolean      NOT NULL DEFAULT true,
    created_at     timestamptz  NOT NULL DEFAULT now(),
    updated_at     timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT fk_menu_categories_restaurant FOREIGN KEY (tenant_id, restaurant_id) REFERENCES restaurants (tenant_id, id),
    CONSTRAINT uq_menu_categories_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT uq_menu_categories_restaurant_id UNIQUE (restaurant_id, id)
);
CREATE INDEX ix_menu_categories_restaurant ON menu_categories (restaurant_id, display_order);

CREATE TABLE menu_items (
    id             uuid          PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid          NOT NULL,
    restaurant_id  uuid          NOT NULL,
    category_id    uuid          NOT NULL,
    name           varchar(150)  NOT NULL,
    description    text,
    base_price     numeric(12,2) NOT NULL,
    image_url      varchar(500),
    display_order  integer       NOT NULL DEFAULT 0,
    is_active      boolean       NOT NULL DEFAULT true,
    created_at     timestamptz   NOT NULL DEFAULT now(),
    updated_at     timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT fk_menu_items_restaurant FOREIGN KEY (tenant_id, restaurant_id) REFERENCES restaurants (tenant_id, id),
    -- BR-005: category must belong to the same restaurant
    CONSTRAINT fk_menu_items_category FOREIGN KEY (restaurant_id, category_id) REFERENCES menu_categories (restaurant_id, id),
    CONSTRAINT uq_menu_items_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT uq_menu_items_restaurant_id UNIQUE (restaurant_id, id),
    CONSTRAINT ck_menu_items_base_price CHECK (base_price >= 0)
);
CREATE INDEX ix_menu_items_category ON menu_items (restaurant_id, category_id, display_order);

CREATE TABLE branch_menu_items (
    id              uuid          PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       uuid          NOT NULL,
    restaurant_id   uuid          NOT NULL,
    branch_id       uuid          NOT NULL,
    menu_item_id    uuid          NOT NULL,
    price_override  numeric(12,2),
    is_available    boolean       NOT NULL DEFAULT true,
    updated_at      timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT fk_branch_menu_items_restaurant FOREIGN KEY (tenant_id, restaurant_id) REFERENCES restaurants (tenant_id, id),
    -- BR-006: branch and item must belong to the same restaurant
    CONSTRAINT fk_branch_menu_items_branch FOREIGN KEY (restaurant_id, branch_id) REFERENCES branches (restaurant_id, id),
    CONSTRAINT fk_branch_menu_items_item FOREIGN KEY (restaurant_id, menu_item_id) REFERENCES menu_items (restaurant_id, id),
    CONSTRAINT uq_branch_menu_items UNIQUE (branch_id, menu_item_id),
    CONSTRAINT ck_branch_menu_items_price CHECK (price_override IS NULL OR price_override >= 0)
);

CREATE TABLE modifier_groups (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       uuid         NOT NULL,
    restaurant_id   uuid         NOT NULL,
    name            varchar(100) NOT NULL,
    min_selections  integer      NOT NULL DEFAULT 0,
    max_selections  integer      NOT NULL DEFAULT 1,
    is_active       boolean      NOT NULL DEFAULT true,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT fk_modifier_groups_restaurant FOREIGN KEY (tenant_id, restaurant_id) REFERENCES restaurants (tenant_id, id),
    CONSTRAINT uq_modifier_groups_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT uq_modifier_groups_restaurant_id UNIQUE (restaurant_id, id),
    CONSTRAINT ck_modifier_groups_selections CHECK (min_selections >= 0 AND max_selections >= 1 AND min_selections <= max_selections)
);

CREATE TABLE modifier_options (
    id                 uuid          PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id          uuid          NOT NULL,
    modifier_group_id  uuid          NOT NULL,
    name               varchar(100)  NOT NULL,
    additional_price   numeric(12,2) NOT NULL DEFAULT 0,
    display_order      integer       NOT NULL DEFAULT 0,
    is_active          boolean       NOT NULL DEFAULT true,
    CONSTRAINT fk_modifier_options_group FOREIGN KEY (tenant_id, modifier_group_id) REFERENCES modifier_groups (tenant_id, id),
    CONSTRAINT uq_modifier_options_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT ck_modifier_options_price CHECK (additional_price >= 0)
);
CREATE INDEX ix_modifier_options_group ON modifier_options (modifier_group_id, display_order);

CREATE TABLE item_modifier_groups (
    id                 uuid    PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id          uuid    NOT NULL,
    restaurant_id      uuid    NOT NULL,
    menu_item_id       uuid    NOT NULL,
    modifier_group_id  uuid    NOT NULL,
    display_order      integer NOT NULL DEFAULT 0,
    CONSTRAINT fk_item_modifier_groups_restaurant FOREIGN KEY (tenant_id, restaurant_id) REFERENCES restaurants (tenant_id, id),
    CONSTRAINT fk_item_modifier_groups_item FOREIGN KEY (restaurant_id, menu_item_id)
        REFERENCES menu_items (restaurant_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_item_modifier_groups_group FOREIGN KEY (restaurant_id, modifier_group_id)
        REFERENCES modifier_groups (restaurant_id, id),
    CONSTRAINT uq_item_modifier_groups UNIQUE (menu_item_id, modifier_group_id)
);

-- ---------------------------------------------------------------------
-- Tables & QR
-- ---------------------------------------------------------------------

CREATE TABLE dining_tables (
    id            uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     uuid        NOT NULL,
    branch_id     uuid        NOT NULL,
    table_number  varchar(20) NOT NULL,
    capacity      integer,
    qr_token      varchar(64) NOT NULL,
    status        varchar(20) NOT NULL DEFAULT 'ACTIVE',
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_dining_tables_branch FOREIGN KEY (tenant_id, branch_id) REFERENCES branches (tenant_id, id),
    CONSTRAINT uq_dining_tables_number UNIQUE (branch_id, table_number),
    CONSTRAINT uq_dining_tables_qr_token UNIQUE (qr_token),
    CONSTRAINT uq_dining_tables_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT uq_dining_tables_branch_id UNIQUE (branch_id, id),
    CONSTRAINT ck_dining_tables_capacity CHECK (capacity IS NULL OR capacity > 0),
    CONSTRAINT ck_dining_tables_qr_token CHECK (length(qr_token) >= 22),
    CONSTRAINT ck_dining_tables_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

-- ---------------------------------------------------------------------
-- Customers & orders
-- ---------------------------------------------------------------------

CREATE TABLE customers (
    id          uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid         NOT NULL REFERENCES tenants (id),
    name        varchar(100),
    phone       varchar(30),
    email       citext,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_customers_tenant_id UNIQUE (tenant_id, id)
);
CREATE UNIQUE INDEX uq_customers_tenant_phone ON customers (tenant_id, phone) WHERE phone IS NOT NULL;

CREATE TABLE branch_order_counters (
    branch_id      uuid    NOT NULL,
    business_date  date    NOT NULL,
    tenant_id      uuid    NOT NULL,
    last_value     integer NOT NULL DEFAULT 0,
    PRIMARY KEY (branch_id, business_date),
    CONSTRAINT fk_branch_order_counters_branch FOREIGN KEY (tenant_id, branch_id) REFERENCES branches (tenant_id, id),
    CONSTRAINT ck_branch_order_counters_value CHECK (last_value >= 0)
);

CREATE TABLE orders (
    id                     uuid          PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id              uuid          NOT NULL,
    branch_id              uuid          NOT NULL,
    table_id               uuid,
    customer_id            uuid,
    created_by             uuid          REFERENCES users (id),
    order_number           varchar(20)   NOT NULL,
    business_date          date          NOT NULL,
    order_type             varchar(20)   NOT NULL,
    source                 varchar(10)   NOT NULL,
    status                 varchar(20)   NOT NULL,
    payment_status         varchar(20)   NOT NULL DEFAULT 'UNPAID',
    customer_name          varchar(100),
    customer_phone         varchar(30),
    notes                  text,
    subtotal               numeric(12,2) NOT NULL,
    discount_amount        numeric(12,2) NOT NULL DEFAULT 0,
    discount_reason        varchar(300),
    service_charge_rate    numeric(5,4)  NOT NULL,
    service_charge_amount  numeric(12,2) NOT NULL DEFAULT 0,
    tax_rate               numeric(5,4)  NOT NULL,
    tax_amount             numeric(12,2) NOT NULL DEFAULT 0,
    total_amount           numeric(12,2) NOT NULL,
    paid_amount            numeric(12,2) NOT NULL DEFAULT 0,
    public_token           varchar(64)   NOT NULL,
    idempotency_key        varchar(100),
    cancellation_reason    varchar(300),
    cancelled_by           uuid          REFERENCES users (id),
    version                integer       NOT NULL DEFAULT 0,
    created_at             timestamptz   NOT NULL DEFAULT now(),
    accepted_at            timestamptz,
    ready_at               timestamptz,
    completed_at           timestamptz,
    cancelled_at           timestamptz,
    updated_at             timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT fk_orders_branch FOREIGN KEY (tenant_id, branch_id) REFERENCES branches (tenant_id, id),
    -- BR-008: table must be in the same branch
    CONSTRAINT fk_orders_table FOREIGN KEY (branch_id, table_id) REFERENCES dining_tables (branch_id, id),
    CONSTRAINT fk_orders_customer FOREIGN KEY (tenant_id, customer_id) REFERENCES customers (tenant_id, id),
    CONSTRAINT uq_orders_number UNIQUE (branch_id, order_number),            -- BR-014
    CONSTRAINT uq_orders_public_token UNIQUE (public_token),
    CONSTRAINT uq_orders_idempotency UNIQUE (branch_id, idempotency_key),    -- ADR-09
    CONSTRAINT uq_orders_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT uq_orders_branch_id UNIQUE (branch_id, id),
    CONSTRAINT ck_orders_type CHECK (order_type IN ('DINE_IN', 'TAKEAWAY', 'PICKUP')),
    CONSTRAINT ck_orders_source CHECK (source IN ('POS', 'QR')),
    CONSTRAINT ck_orders_status CHECK (status IN ('NEW', 'ACCEPTED', 'PREPARING', 'READY', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_orders_payment_status CHECK (payment_status IN ('UNPAID', 'PARTIALLY_PAID', 'PAID', 'PARTIALLY_REFUNDED', 'REFUNDED')),
    CONSTRAINT ck_orders_amounts CHECK (
        subtotal >= 0 AND discount_amount >= 0 AND discount_amount <= subtotal
        AND service_charge_amount >= 0 AND tax_amount >= 0 AND total_amount >= 0 AND paid_amount >= 0),
    CONSTRAINT ck_orders_rates CHECK (service_charge_rate BETWEEN 0 AND 1 AND tax_rate BETWEEN 0 AND 1),
    CONSTRAINT ck_orders_qr_dine_in CHECK (source <> 'QR' OR (order_type = 'DINE_IN' AND table_id IS NOT NULL)),
    CONSTRAINT ck_orders_table_only_dine_in CHECK (order_type = 'DINE_IN' OR table_id IS NULL),
    CONSTRAINT ck_orders_pos_creator CHECK (source <> 'POS' OR created_by IS NOT NULL),
    CONSTRAINT ck_orders_cancelled CHECK (
        status <> 'CANCELLED' OR (cancellation_reason IS NOT NULL AND cancelled_at IS NOT NULL))
);
CREATE INDEX ix_orders_branch_date ON orders (tenant_id, branch_id, business_date DESC);
CREATE INDEX ix_orders_active ON orders (branch_id, status) WHERE status NOT IN ('COMPLETED', 'CANCELLED');
CREATE INDEX ix_orders_active_table ON orders (table_id)
    WHERE table_id IS NOT NULL AND status NOT IN ('COMPLETED', 'CANCELLED');

CREATE TABLE order_items (
    id                    uuid          PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id             uuid          NOT NULL,
    order_id              uuid          NOT NULL,
    menu_item_id          uuid          NOT NULL,
    item_name             varchar(150)  NOT NULL,
    unit_price            numeric(12,2) NOT NULL,
    quantity              integer       NOT NULL,
    modifiers_total       numeric(12,2) NOT NULL DEFAULT 0,
    line_total            numeric(12,2) NOT NULL,
    special_instructions  text,
    CONSTRAINT fk_order_items_order FOREIGN KEY (tenant_id, order_id) REFERENCES orders (tenant_id, id),
    CONSTRAINT fk_order_items_menu_item FOREIGN KEY (tenant_id, menu_item_id) REFERENCES menu_items (tenant_id, id),
    CONSTRAINT uq_order_items_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT ck_order_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_order_items_amounts CHECK (unit_price >= 0 AND modifiers_total >= 0 AND line_total >= 0)
);
CREATE INDEX ix_order_items_order ON order_items (order_id);

CREATE TABLE order_item_modifiers (
    id                  uuid          PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           uuid          NOT NULL,
    order_item_id       uuid          NOT NULL,
    modifier_option_id  uuid          NOT NULL,
    group_name          varchar(100)  NOT NULL,
    option_name         varchar(100)  NOT NULL,
    additional_price    numeric(12,2) NOT NULL,
    CONSTRAINT fk_order_item_modifiers_item FOREIGN KEY (tenant_id, order_item_id) REFERENCES order_items (tenant_id, id),
    CONSTRAINT fk_order_item_modifiers_option FOREIGN KEY (tenant_id, modifier_option_id) REFERENCES modifier_options (tenant_id, id),
    CONSTRAINT ck_order_item_modifiers_price CHECK (additional_price >= 0)
);
CREATE INDEX ix_order_item_modifiers_item ON order_item_modifiers (order_item_id);

CREATE TABLE order_status_history (
    id               uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        uuid         NOT NULL,
    order_id         uuid         NOT NULL,
    previous_status  varchar(20),
    new_status       varchar(20)  NOT NULL,
    changed_by       uuid         REFERENCES users (id),
    reason           varchar(300),
    changed_at       timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT fk_order_status_history_order FOREIGN KEY (tenant_id, order_id) REFERENCES orders (tenant_id, id),
    CONSTRAINT ck_order_status_history_prev CHECK (previous_status IS NULL OR previous_status IN
        ('NEW', 'ACCEPTED', 'PREPARING', 'READY', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_order_status_history_new CHECK (new_status IN
        ('NEW', 'ACCEPTED', 'PREPARING', 'READY', 'COMPLETED', 'CANCELLED'))
);
CREATE INDEX ix_order_status_history_order ON order_status_history (order_id, changed_at);

-- ---------------------------------------------------------------------
-- Payments
-- ---------------------------------------------------------------------

CREATE TABLE payments (
    id                   uuid          PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id            uuid          NOT NULL,
    branch_id            uuid          NOT NULL,
    order_id             uuid          NOT NULL,
    payment_type         varchar(10)   NOT NULL DEFAULT 'PAYMENT',
    method               varchar(10)   NOT NULL,
    status               varchar(10)   NOT NULL DEFAULT 'SUCCESS',
    amount               numeric(12,2) NOT NULL,
    tendered_amount      numeric(12,2),
    change_amount        numeric(12,2),
    reference            varchar(100),
    refunded_payment_id  uuid,
    idempotency_key      varchar(100),
    recorded_by          uuid          NOT NULL REFERENCES users (id),
    notes                text,
    paid_at              timestamptz   NOT NULL DEFAULT now(),
    created_at           timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT fk_payments_order FOREIGN KEY (tenant_id, order_id) REFERENCES orders (tenant_id, id),
    -- BR-013: payment branch must match the order's branch
    CONSTRAINT fk_payments_order_branch FOREIGN KEY (branch_id, order_id) REFERENCES orders (branch_id, id),
    CONSTRAINT fk_payments_refunded FOREIGN KEY (tenant_id, refunded_payment_id) REFERENCES payments (tenant_id, id),
    CONSTRAINT uq_payments_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT uq_payments_idempotency UNIQUE (order_id, idempotency_key),
    CONSTRAINT ck_payments_type CHECK (payment_type IN ('PAYMENT', 'REFUND')),
    CONSTRAINT ck_payments_method CHECK (method IN ('CASH', 'CARD')),
    CONSTRAINT ck_payments_status CHECK (status IN ('SUCCESS', 'FAILED', 'VOIDED')),
    CONSTRAINT ck_payments_amount CHECK (amount > 0),
    CONSTRAINT ck_payments_refund_link CHECK ((payment_type = 'REFUND') = (refunded_payment_id IS NOT NULL)),
    CONSTRAINT ck_payments_cash_tender CHECK (
        (tendered_amount IS NULL AND change_amount IS NULL)
        OR (method = 'CASH' AND payment_type = 'PAYMENT'
            AND tendered_amount >= amount AND change_amount = tendered_amount - amount))
);
CREATE INDEX ix_payments_order ON payments (order_id);
CREATE INDEX ix_payments_branch_paid_at ON payments (tenant_id, branch_id, paid_at);
CREATE INDEX ix_payments_refunded ON payments (refunded_payment_id) WHERE refunded_payment_id IS NOT NULL;

-- ---------------------------------------------------------------------
-- Audit
-- ---------------------------------------------------------------------

CREATE TABLE audit_logs (
    id             uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid         REFERENCES tenants (id),   -- NULL = platform action
    actor_user_id  uuid         REFERENCES users (id),     -- NULL = system / customer
    action         varchar(80)  NOT NULL,
    entity_type    varchar(50),
    entity_id      uuid,
    details        jsonb        NOT NULL DEFAULT '{}'::jsonb,
    ip_address     inet,
    created_at     timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX ix_audit_logs_tenant_created ON audit_logs (tenant_id, created_at DESC);
CREATE INDEX ix_audit_logs_entity ON audit_logs (entity_type, entity_id);

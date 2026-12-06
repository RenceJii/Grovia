-- Complete schema reference (migrations V1 through V4 combined).
-- Grovia creates and upgrades its database automatically on startup; this consolidated script
-- is for reading or a manual import in phpMyAdmin: create the database first:
--   CREATE DATABASE grovia CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- =====================================================================================
-- Grovia: Grocery Wholesale Distribution System -- schema version 4
-- Target: MariaDB 10.4+ (XAMPP) and MySQL 8.0+. Engine InnoDB (transactions, foreign keys).
--
-- Design notes
--  * One users table holds what every account shares (name, e-mail, sign-in). Each role has
--    its own table keyed by the same user_id (table-per-subtype). The (user_id, role) foreign
--    key makes the subtypes exclusive: a customers row can only belong to a CUSTOMER user.
--  * Money is DECIMAL (never FLOAT): unit prices DECIMAL(12,2), totals and costs DECIMAL(15,2).
--  * Every rule the application enforces is repeated here as a constraint (NOT NULL, UNIQUE,
--    CHECK, FOREIGN KEY), so data typed into phpMyAdmin is held to the same rules.
--  * ON DELETE RESTRICT everywhere except two compositions: an order owns its items, and a
--    user row owns its role row. Records with history are never removed by a cascade.
--  * Statuses are ENUMs holding the Java enum names; labels are formatted by the app.
--  * created_at / updated_at are kept by the database for auditing; the app does not write them.
--  * The app's connections run with sql_mode STRICT_ALL_TABLES, so bad data is rejected,
--    never silently truncated. MariaDB enforces CHECK constraints from 10.2.1.
--  * Statements are separated by ";" at the end of a line; there are no procedures or triggers.
-- =====================================================================================

CREATE TABLE IF NOT EXISTS service_areas (
    area_id      INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    barangay     VARCHAR(60)   NOT NULL,
    district     ENUM('North District', 'South District') NOT NULL,
    distance_km  DECIMAL(5,2)  NOT NULL COMMENT 'road distance from the Cebu City hub',
    is_active    TINYINT(1)    NOT NULL DEFAULT 1,
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_service_areas PRIMARY KEY (area_id),
    CONSTRAINT uq_service_areas_barangay UNIQUE (barangay),
    CONSTRAINT ck_service_areas_distance CHECK (distance_km BETWEEN 0.10 AND 100.00),
    CONSTRAINT ck_service_areas_active CHECK (is_active IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Cebu City barangays served by deliveries';

CREATE TABLE IF NOT EXISTS users (
    user_id        INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    role           ENUM('ADMINISTRATOR', 'CUSTOMER', 'SUPPLIER', 'RIDER') NOT NULL,
    full_name      VARCHAR(80)   NOT NULL DEFAULT '' COMMENT 'suppliers may leave the contact person empty',
    email          VARCHAR(80)   NULL COMMENT 'stored lower-case; NULL when not given (suppliers only)',
    gmail_address  VARCHAR(80)   NULL COMMENT 'optional linked @gmail.com address',
    username       VARCHAR(50)   NULL COMMENT 'NULL for accounts that cannot sign in',
    password_hash  VARCHAR(255)  NULL COMMENT 'pbkdf2_sha256$iterations$salt$hash; never the password',
    created_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_users PRIMARY KEY (user_id),
    CONSTRAINT uq_users_id_role UNIQUE (user_id, role),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT ck_users_full_name CHECK (full_name <> '' OR role = 'SUPPLIER'),
    CONSTRAINT ck_users_email CHECK (email IS NULL OR email LIKE '%_@_%._%'),
    CONSTRAINT ck_users_credentials CHECK ((username IS NULL) = (password_hash IS NULL))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Every account; the role tables below hold what is specific to each role';

CREATE TABLE IF NOT EXISTS customers (
    user_id                 INT UNSIGNED  NOT NULL,
    role                    ENUM('ADMINISTRATOR', 'CUSTOMER', 'SUPPLIER', 'RIDER') NOT NULL DEFAULT 'CUSTOMER' COMMENT 'always CUSTOMER; part of the subtype key',
    business_name           VARCHAR(80)   NOT NULL DEFAULT '',
    contact_number          VARCHAR(20)   NOT NULL,
    delivery_address        VARCHAR(150)  NOT NULL,
    service_area_id         INT UNSIGNED  NOT NULL COMMENT 'the customer''s barangay',
    membership_status       ENUM('NONE', 'PENDING', 'APPROVED', 'DENIED') NOT NULL DEFAULT 'NONE',
    membership_tier         ENUM('STANDARD', 'SILVER', 'GOLD') NOT NULL DEFAULT 'STANDARD',
    membership_documents    VARCHAR(200)  NOT NULL DEFAULT '',
    membership_reviewed_by  VARCHAR(80)   NOT NULL DEFAULT '' COMMENT 'name of the reviewing administrator',
    registered_on           DATE          NOT NULL,
    consecutive_cancellations INT UNSIGNED NOT NULL DEFAULT 0,
    warning_notice          VARCHAR(300)  NOT NULL DEFAULT '',
    warning_sent_at         DATETIME      NULL,
    CONSTRAINT pk_customers PRIMARY KEY (user_id),
    CONSTRAINT ck_customers_role CHECK (role = 'CUSTOMER'),
    CONSTRAINT fk_customers_user FOREIGN KEY (user_id, role) REFERENCES users (user_id, role)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_customers_service_area FOREIGN KEY (service_area_id) REFERENCES service_areas (area_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX ix_customers_membership_status (membership_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Client role: buyers, members and non-members';

CREATE TABLE IF NOT EXISTS suppliers (
    user_id           INT UNSIGNED  NOT NULL,
    role              ENUM('ADMINISTRATOR', 'CUSTOMER', 'SUPPLIER', 'RIDER') NOT NULL DEFAULT 'SUPPLIER' COMMENT 'always SUPPLIER; part of the subtype key',
    company_name      VARCHAR(80)   NOT NULL,
    business_permit_tin VARCHAR(60) NOT NULL DEFAULT '',
    category          ENUM('Meat', 'Fruits & Vegetables', 'Seafood', 'Rice, Baking & Pantry', 'Dairy') NOT NULL,
    products_offered  VARCHAR(250)  NOT NULL,
    service_area      VARCHAR(200)  NOT NULL COMMENT 'free text, e.g. Cebu Province, Visayas & Mindanao',
    contact_number    VARCHAR(20)   NOT NULL,
    alternate_number  VARCHAR(20)   NOT NULL DEFAULT '',
    address           VARCHAR(150)  NOT NULL DEFAULT '',
    warehouse_address VARCHAR(150)  NOT NULL DEFAULT '',
    logo              VARCHAR(100)  NOT NULL DEFAULT '' COMMENT 'image file bundled with the app',
    is_verified       TINYINT(1)    NOT NULL DEFAULT 0,
    CONSTRAINT pk_suppliers PRIMARY KEY (user_id),
    CONSTRAINT ck_suppliers_role CHECK (role = 'SUPPLIER'),
    CONSTRAINT uq_suppliers_company_name UNIQUE (company_name),
    CONSTRAINT fk_suppliers_user FOREIGN KEY (user_id, role) REFERENCES users (user_id, role)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT ck_suppliers_verified CHECK (is_verified IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Supplier role: wholesalers whose products are listed';

CREATE TABLE IF NOT EXISTS administrators (
    user_id      INT UNSIGNED  NOT NULL,
    role         ENUM('ADMINISTRATOR', 'CUSTOMER', 'SUPPLIER', 'RIDER') NOT NULL DEFAULT 'ADMINISTRATOR' COMMENT 'always ADMINISTRATOR; part of the subtype key',
    admin_level  ENUM('Super Admin', 'Operations Manager', 'Customer Service', 'Staff') NOT NULL DEFAULT 'Staff',
    CONSTRAINT pk_administrators PRIMARY KEY (user_id),
    CONSTRAINT ck_administrators_role CHECK (role = 'ADMINISTRATOR'),
    CONSTRAINT fk_administrators_user FOREIGN KEY (user_id, role) REFERENCES users (user_id, role)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Administrator role';

CREATE TABLE IF NOT EXISTS riders (
    user_id         INT UNSIGNED  NOT NULL,
    role            ENUM('ADMINISTRATOR', 'CUSTOMER', 'SUPPLIER', 'RIDER') NOT NULL DEFAULT 'RIDER' COMMENT 'always RIDER; part of the subtype key',
    contact_number    VARCHAR(20)   NOT NULL,
    vehicle_type      VARCHAR(30)   NOT NULL DEFAULT '',
    plate_number      VARCHAR(30)   NOT NULL DEFAULT '',
    vehicle           VARCHAR(60)   NOT NULL,
    is_active         TINYINT(1)    NOT NULL DEFAULT 1,
    rider_status      ENUM('ACTIVE', 'OFF_DUTY', 'SICK_LEAVE', 'LEAVE') NOT NULL DEFAULT 'ACTIVE',
    status_updated_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_riders PRIMARY KEY (user_id),
    CONSTRAINT ck_riders_role CHECK (role = 'RIDER'),
    CONSTRAINT fk_riders_user FOREIGN KEY (user_id, role) REFERENCES users (user_id, role)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT ck_riders_active CHECK (is_active IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Rider role: delivers the orders assigned to them';

CREATE TABLE IF NOT EXISTS products (
    product_id               INT UNSIGNED   NOT NULL AUTO_INCREMENT,
    supplier_id              INT UNSIGNED   NOT NULL,
    name                     VARCHAR(80)    NOT NULL,
    category                 VARCHAR(40)    NOT NULL,
    unit                     VARCHAR(30)    NOT NULL,
    description              VARCHAR(250)   NOT NULL DEFAULT '',
    retail_price             DECIMAL(12,2)  NOT NULL,
    wholesale_price          DECIMAL(12,2)  NOT NULL,
    wholesale_min_qty        INT UNSIGNED   NOT NULL COMMENT 'wholesale price applies from this quantity',
    member_discount_percent  DECIMAL(5,2)   NOT NULL DEFAULT 0.00,
    stock_quantity           INT UNSIGNED   NOT NULL DEFAULT 0,
    reorder_level            INT UNSIGNED   NOT NULL DEFAULT 0,
    is_registered            TINYINT(1)     NOT NULL DEFAULT 1,
    created_at               TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at               TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_products PRIMARY KEY (product_id),
    CONSTRAINT uq_products_supplier_name UNIQUE (supplier_id, name),
    CONSTRAINT fk_products_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_products_retail_price CHECK (retail_price BETWEEN 0.01 AND 1000000.00),
    CONSTRAINT ck_products_wholesale_price CHECK (wholesale_price >= 0.01 AND wholesale_price < retail_price),
    CONSTRAINT ck_products_wholesale_min_qty CHECK (wholesale_min_qty BETWEEN 2 AND 100000),
    CONSTRAINT ck_products_member_discount CHECK (member_discount_percent BETWEEN 0.00 AND 50.00),
    INDEX ix_products_category (category)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Product listings with retail, wholesale and member pricing';

CREATE TABLE IF NOT EXISTS orders (
    order_id      INT UNSIGNED   NOT NULL AUTO_INCREMENT,
    customer_id   INT UNSIGNED   NOT NULL,
    order_date    DATETIME       NOT NULL,
    customer_tag  ENUM('Member', 'Non-member') NOT NULL COMMENT 'membership when the order was placed',
    status        ENUM('PENDING', 'PREPARING', 'DIRECT_PURCHASE', 'OUT_FOR_DELIVERY', 'DELIVERED', 'COMPLETED', 'CANCELLED')
                  NOT NULL DEFAULT 'PENDING',
    fulfillment   ENUM('DELIVERY', 'PICKUP') NOT NULL,
    notes         VARCHAR(300)   NOT NULL DEFAULT '',
    total_amount  DECIMAL(15,2)  NOT NULL DEFAULT 0.00 COMMENT 'items + delivery fee, as charged',
    created_at    TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_orders PRIMARY KEY (order_id),
    CONSTRAINT fk_orders_customer FOREIGN KEY (customer_id) REFERENCES customers (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_orders_total CHECK (total_amount >= 0),
    CONSTRAINT ck_orders_pickup_status CHECK (fulfillment = 'DELIVERY' OR status NOT IN ('OUT_FOR_DELIVERY', 'DELIVERED')),
    INDEX ix_orders_status (status),
    INDEX ix_orders_order_date (order_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Sales orders placed by or for a customer';

CREATE TABLE IF NOT EXISTS order_items (
    order_item_id       INT UNSIGNED   NOT NULL AUTO_INCREMENT,
    order_id            INT UNSIGNED   NOT NULL,
    product_id          INT UNSIGNED   NOT NULL,
    quantity            INT UNSIGNED   NOT NULL,
    applied_unit_price  DECIMAL(12,2)  NOT NULL COMMENT 'price charged, after wholesale and member rules',
    pricing_label       VARCHAR(40)    NOT NULL DEFAULT 'Retail',
    CONSTRAINT pk_order_items PRIMARY KEY (order_item_id),
    CONSTRAINT uq_order_items_order_product UNIQUE (order_id, product_id),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (order_id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products (product_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_order_items_quantity CHECK (quantity BETWEEN 1 AND 100000),
    CONSTRAINT ck_order_items_price CHECK (applied_unit_price >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Lines of an order; one line per product';

CREATE TABLE IF NOT EXISTS deliveries (
    delivery_id             INT UNSIGNED   NOT NULL AUTO_INCREMENT,
    order_id                INT UNSIGNED   NOT NULL,
    service_area_id         INT UNSIGNED   NOT NULL,
    rider_id                INT UNSIGNED   NULL COMMENT 'NULL until a rider is assigned',
    address                 VARCHAR(150)   NOT NULL,
    distance_km             DECIMAL(5,2)   NOT NULL COMMENT 'distance used for the fee, as recorded',
    fee_before_discount     DECIMAL(10,2)  NOT NULL,
    member_discount_amount  DECIMAL(10,2)  NOT NULL DEFAULT 0.00,
    delivery_fee            DECIMAL(10,2)  NOT NULL,
    status                  ENUM('PENDING', 'OUT_FOR_DELIVERY', 'DELIVERED', 'FAILED') NOT NULL DEFAULT 'PENDING',
    dispatch_details        VARCHAR(120)   NOT NULL DEFAULT '',
    last_updated            DATETIME       NOT NULL,
    created_at              TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_deliveries PRIMARY KEY (delivery_id),
    CONSTRAINT uq_deliveries_order UNIQUE (order_id),
    CONSTRAINT fk_deliveries_order FOREIGN KEY (order_id) REFERENCES orders (order_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_deliveries_service_area FOREIGN KEY (service_area_id) REFERENCES service_areas (area_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_deliveries_rider FOREIGN KEY (rider_id) REFERENCES riders (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_deliveries_amounts CHECK (member_discount_amount >= 0 AND delivery_fee >= 0
        AND fee_before_discount >= delivery_fee),
    CONSTRAINT ck_deliveries_distance CHECK (distance_km >= 0),
    INDEX ix_deliveries_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Cebu City delivery of an order; at most one per order';

CREATE TABLE IF NOT EXISTS restock_transactions (
    restock_id      INT UNSIGNED   NOT NULL AUTO_INCREMENT,
    product_id      INT UNSIGNED   NOT NULL,
    supplier_id     INT UNSIGNED   NOT NULL COMMENT 'supplier of the product when restocked',
    quantity_added  INT UNSIGNED   NOT NULL,
    unit_cost       DECIMAL(12,2)  NOT NULL,
    restock_cost    DECIMAL(15,2)  NOT NULL COMMENT 'quantity_added x unit_cost',
    restock_date    DATE           NOT NULL,
    remarks         VARCHAR(200)   NOT NULL DEFAULT '',
    created_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_restock_transactions PRIMARY KEY (restock_id),
    CONSTRAINT fk_restock_transactions_product FOREIGN KEY (product_id) REFERENCES products (product_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_restock_transactions_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_restock_transactions_quantity CHECK (quantity_added BETWEEN 1 AND 100000),
    CONSTRAINT ck_restock_transactions_cost CHECK (unit_cost >= 0.01 AND restock_cost >= 0),
    INDEX ix_restock_transactions_date (restock_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Stock received from suppliers';

CREATE TABLE IF NOT EXISTS delivery_settings (
    settings_id                       TINYINT UNSIGNED  NOT NULL DEFAULT 1,
    base_fee                          DECIMAL(10,2)     NOT NULL,
    rate_per_km                       DECIMAL(10,2)     NOT NULL,
    max_distance_km                   DECIMAL(5,2)      NOT NULL,
    member_delivery_discount_percent  DECIMAL(5,2)      NOT NULL,
    updated_at                        TIMESTAMP         NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_delivery_settings PRIMARY KEY (settings_id),
    CONSTRAINT ck_delivery_settings_single_row CHECK (settings_id = 1),
    CONSTRAINT ck_delivery_settings_base_fee CHECK (base_fee BETWEEN 0 AND 1000),
    CONSTRAINT ck_delivery_settings_rate CHECK (rate_per_km BETWEEN 0 AND 500),
    CONSTRAINT ck_delivery_settings_max_distance CHECK (max_distance_km BETWEEN 1 AND 100),
    CONSTRAINT ck_delivery_settings_discount CHECK (member_delivery_discount_percent BETWEEN 0 AND 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Delivery fee rules: fee = base_fee + rate_per_km x distance, less the member discount';

CREATE TABLE IF NOT EXISTS supplier_expenses (
    expense_id    INT UNSIGNED   NOT NULL AUTO_INCREMENT,
    supplier_id   INT UNSIGNED   NOT NULL,
    category      VARCHAR(60)    NOT NULL,
    description   VARCHAR(200)   NOT NULL DEFAULT '',
    amount        DECIMAL(15,2)  NOT NULL,
    expense_date  DATE           NOT NULL,
    created_at    TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_supplier_expenses PRIMARY KEY (expense_id),
    CONSTRAINT fk_supplier_expenses_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_supplier_expenses_amount CHECK (amount >= 0.01),
    INDEX ix_supplier_expenses_date (expense_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Operational expenses recorded by suppliers';

CREATE TABLE IF NOT EXISTS chat_messages (
    message_id    INT UNSIGNED   NOT NULL AUTO_INCREMENT,
    sender_id     INT UNSIGNED   NOT NULL,
    recipient_id  INT UNSIGNED   NOT NULL,
    body          VARCHAR(1000)  NOT NULL,
    sent_at       DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_read       TINYINT(1)     NOT NULL DEFAULT 0,
    CONSTRAINT pk_chat_messages PRIMARY KEY (message_id),
    CONSTRAINT fk_chat_sender FOREIGN KEY (sender_id) REFERENCES users (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_chat_recipient FOREIGN KEY (recipient_id) REFERENCES users (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_chat_not_self CHECK (sender_id <> recipient_id),
    INDEX ix_chat_pair_time (sender_id, recipient_id, sent_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Role-scoped direct messages between platform participants';

CREATE TABLE IF NOT EXISTS issue_reports (
    report_id       INT UNSIGNED   NOT NULL AUTO_INCREMENT,
    reporter_id     INT UNSIGNED   NOT NULL,
    category        VARCHAR(40)    NOT NULL,
    subject         VARCHAR(120)   NOT NULL,
    description     VARCHAR(2000)  NOT NULL,
    status          VARCHAR(20)    NOT NULL DEFAULT 'OPEN',
    submitted_at    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    admin_feedback  VARCHAR(2000)  NOT NULL DEFAULT '',
    responded_by    INT UNSIGNED   NULL,
    responded_at    DATETIME       NULL,
    CONSTRAINT pk_issue_reports PRIMARY KEY (report_id),
    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES users (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_report_responder FOREIGN KEY (responded_by) REFERENCES users (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_report_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED')),
    INDEX ix_report_status_time (status, submitted_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Problems reported by clients, suppliers and riders, with administrator feedback';

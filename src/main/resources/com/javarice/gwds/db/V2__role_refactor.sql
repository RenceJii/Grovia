-- =====================================================================================
-- Grovia: Role Refactor & Feature Handoff -- schema version 2
-- Adds Gmail linking, role-specific signup fields, rider status tracking,
-- product registration flags, Direct Purchase order status, client cancellation
-- tracking / warning notices, membership tiers, and supplier operational expenses.
-- =====================================================================================

ALTER TABLE users
    ADD COLUMN gmail_address VARCHAR(80) NULL AFTER email;

ALTER TABLE customers
    ADD COLUMN membership_tier ENUM('STANDARD', 'SILVER', 'GOLD') NOT NULL DEFAULT 'STANDARD' AFTER membership_status,
    ADD COLUMN consecutive_cancellations INT UNSIGNED NOT NULL DEFAULT 0 AFTER registered_on,
    ADD COLUMN warning_notice VARCHAR(300) NOT NULL DEFAULT '' AFTER consecutive_cancellations,
    ADD COLUMN warning_sent_at DATETIME NULL AFTER warning_notice;

ALTER TABLE suppliers
    ADD COLUMN business_permit_tin VARCHAR(60) NOT NULL DEFAULT '' AFTER company_name,
    ADD COLUMN warehouse_address VARCHAR(150) NOT NULL DEFAULT '' AFTER address;

ALTER TABLE riders
    ADD COLUMN vehicle_type VARCHAR(30) NOT NULL DEFAULT '' AFTER contact_number,
    ADD COLUMN plate_number VARCHAR(30) NOT NULL DEFAULT '' AFTER vehicle_type,
    ADD COLUMN rider_status ENUM('ACTIVE', 'OFF_DUTY', 'SICK_LEAVE', 'LEAVE') NOT NULL DEFAULT 'ACTIVE' AFTER is_active,
    ADD COLUMN status_updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP AFTER rider_status;

ALTER TABLE products
    ADD COLUMN is_registered TINYINT(1) NOT NULL DEFAULT 1 AFTER reorder_level;

ALTER TABLE orders
    MODIFY COLUMN status ENUM('PENDING', 'PREPARING', 'DIRECT_PURCHASE', 'OUT_FOR_DELIVERY', 'DELIVERED', 'COMPLETED', 'CANCELLED')
    NOT NULL DEFAULT 'PENDING';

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

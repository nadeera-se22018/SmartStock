-- SmartStock core schema
-- Target database: MySQL 8.0+
-- Spring Boot can execute this file during startup when:
-- spring.sql.init.mode=always

CREATE TABLE IF NOT EXISTS roles (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(50) NOT NULL UNIQUE,
    description VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS permissions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(80) NOT NULL UNIQUE,
    email VARCHAR(180) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    first_name VARCHAR(80) NOT NULL,
    last_name VARCHAR(80),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_roles_role
        FOREIGN KEY (role_id) REFERENCES roles (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS role_permissions (
    role_id BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_role_permissions_role
        FOREIGN KEY (role_id) REFERENCES roles (id),
    CONSTRAINT fk_role_permissions_permission
        FOREIGN KEY (permission_id) REFERENCES permissions (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS categories (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    parent_id BIGINT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(255),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_categories_parent_name (parent_id, name),
    CONSTRAINT fk_categories_parent
        FOREIGN KEY (parent_id) REFERENCES categories (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS products (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    category_id BIGINT NULL,
    sku VARCHAR(80) NOT NULL UNIQUE,
    barcode VARCHAR(100) UNIQUE,
    name VARCHAR(180) NOT NULL,
    description TEXT,
    image_url VARCHAR(500),
    cost_price DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    selling_price DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    reorder_level DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    unit VARCHAR(30) NOT NULL DEFAULT 'unit',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_products_category
        FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT chk_products_cost_price CHECK (cost_price >= 0),
    CONSTRAINT chk_products_selling_price CHECK (selling_price >= 0),
    CONSTRAINT chk_products_reorder_level CHECK (reorder_level >= 0)
) ENGINE=InnoDB;

ALTER TABLE categories ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE products ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS suppliers (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(180) NOT NULL,
    normalized_name VARCHAR(180) NOT NULL,
    contact_person VARCHAR(180),
    email VARCHAR(255),
    phone VARCHAR(30),
    address TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_suppliers_normalized_name UNIQUE (normalized_name),
    INDEX idx_suppliers_name (name),
    INDEX idx_suppliers_normalized_name (normalized_name),
    INDEX idx_suppliers_email (email),
    INDEX idx_suppliers_phone (phone),
    INDEX idx_suppliers_active (is_active)
) ENGINE=InnoDB;

ALTER TABLE suppliers ADD COLUMN IF NOT EXISTS normalized_name VARCHAR(180);
ALTER TABLE suppliers MODIFY COLUMN contact_person VARCHAR(180);
ALTER TABLE suppliers MODIFY COLUMN email VARCHAR(255);
ALTER TABLE suppliers MODIFY COLUMN phone VARCHAR(30);
ALTER TABLE suppliers ADD COLUMN IF NOT EXISTS address TEXT;
ALTER TABLE suppliers ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
UPDATE suppliers
SET normalized_name = LOWER(TRIM(REGEXP_REPLACE(name, '[[:space:]]+', ' ')))
WHERE normalized_name IS NULL OR normalized_name = '';
ALTER TABLE suppliers MODIFY COLUMN normalized_name VARCHAR(180) NOT NULL;
ALTER TABLE suppliers ADD UNIQUE INDEX IF NOT EXISTS uk_suppliers_normalized_name (normalized_name);
ALTER TABLE suppliers ADD INDEX IF NOT EXISTS idx_suppliers_normalized_name (normalized_name);
ALTER TABLE suppliers ADD INDEX IF NOT EXISTS idx_suppliers_phone (phone);
ALTER TABLE suppliers ADD INDEX IF NOT EXISTS idx_suppliers_active (is_active);

CREATE TABLE IF NOT EXISTS customers (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(180) NOT NULL,
    email VARCHAR(255),
    normalized_email VARCHAR(255),
    phone VARCHAR(50),
    normalized_phone VARCHAR(15),
    address VARCHAR(500),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_customers_name (name),
    INDEX idx_customers_phone (phone),
    INDEX idx_customers_active (is_active),
    UNIQUE INDEX uk_customers_normalized_email (normalized_email),
    UNIQUE INDEX uk_customers_normalized_phone (normalized_phone),
    CONSTRAINT chk_customers_name_nonblank CHECK (CHAR_LENGTH(TRIM(name)) > 0),
    CONSTRAINT chk_customers_phone_format CHECK (
        phone IS NULL OR (
            TRIM(phone) REGEXP '^[+]?[0-9(). -]+$'
            AND normalized_phone IS NOT NULL
            AND CHAR_LENGTH(normalized_phone) BETWEEN 7 AND 15
        )
    )
) ENGINE=InnoDB;

ALTER TABLE customers MODIFY COLUMN email VARCHAR(255);
ALTER TABLE customers ADD COLUMN IF NOT EXISTS normalized_email VARCHAR(255);
ALTER TABLE customers ADD COLUMN IF NOT EXISTS normalized_phone VARCHAR(15);
ALTER TABLE customers ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
UPDATE customers
SET name = REGEXP_REPLACE(TRIM(name), '[[:space:]]+', ' '),
    email = NULLIF(TRIM(email), ''),
    phone = NULLIF(TRIM(phone), ''),
    address = NULLIF(TRIM(address), ''),
    updated_at = updated_at
WHERE name <> REGEXP_REPLACE(TRIM(name), '[[:space:]]+', ' ')
    OR (email IS NOT NULL AND (email <> TRIM(email) OR TRIM(email) = ''))
    OR (phone IS NOT NULL AND (phone <> TRIM(phone) OR TRIM(phone) = ''))
    OR (address IS NOT NULL AND (address <> TRIM(address) OR TRIM(address) = ''));
UPDATE customers
SET normalized_email = NULLIF(LOWER(TRIM(email)), ''),
    updated_at = updated_at
WHERE normalized_email IS NULL;
UPDATE customers
SET normalized_phone = NULLIF(REGEXP_REPLACE(TRIM(phone), '[^0-9]', ''), ''),
    updated_at = updated_at
WHERE normalized_phone IS NULL;

SET @customers_name_check_exists = (
    SELECT COUNT(*) FROM information_schema.check_constraints
    WHERE constraint_schema = DATABASE() AND constraint_name = 'chk_customers_name_nonblank'
);
SET @customers_name_check_sql = IF(
    @customers_name_check_exists = 0,
    'ALTER TABLE customers ADD CONSTRAINT chk_customers_name_nonblank CHECK (CHAR_LENGTH(TRIM(name)) > 0)',
    'SELECT 1'
);
PREPARE customers_name_check_stmt FROM @customers_name_check_sql;
EXECUTE customers_name_check_stmt;
DEALLOCATE PREPARE customers_name_check_stmt;

SET @customers_phone_check_exists = (
    SELECT COUNT(*) FROM information_schema.check_constraints
    WHERE constraint_schema = DATABASE() AND constraint_name = 'chk_customers_phone_format'
);
SET @customers_phone_check_sql = IF(
    @customers_phone_check_exists = 0,
    'ALTER TABLE customers ADD CONSTRAINT chk_customers_phone_format CHECK (phone IS NULL OR (TRIM(phone) REGEXP ''^[+]?[0-9(). -]+$'' AND normalized_phone IS NOT NULL AND CHAR_LENGTH(normalized_phone) BETWEEN 7 AND 15))',
    'SELECT 1'
);
PREPARE customers_phone_check_stmt FROM @customers_phone_check_sql;
EXECUTE customers_phone_check_stmt;
DEALLOCATE PREPARE customers_phone_check_stmt;

ALTER TABLE customers ADD UNIQUE INDEX IF NOT EXISTS uk_customers_normalized_email (normalized_email);
ALTER TABLE customers ADD UNIQUE INDEX IF NOT EXISTS uk_customers_normalized_phone (normalized_phone);
ALTER TABLE customers ADD INDEX IF NOT EXISTS idx_customers_active (is_active);

CREATE TABLE IF NOT EXISTS purchase_orders (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    supplier_id BIGINT NOT NULL,
    created_by BIGINT NOT NULL,
    order_number VARCHAR(50) NOT NULL UNIQUE,
    status ENUM('DRAFT', 'SUBMITTED', 'PARTIALLY_RECEIVED', 'RECEIVED', 'CANCELLED')
        NOT NULL DEFAULT 'DRAFT',
    order_date DATE NOT NULL,
    expected_date DATE NULL,
    subtotal DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    tax_amount DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    total_amount DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_purchase_orders_supplier
        FOREIGN KEY (supplier_id) REFERENCES suppliers (id),
    CONSTRAINT fk_purchase_orders_created_by
        FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT chk_purchase_orders_amounts CHECK (
        subtotal >= 0 AND tax_amount >= 0 AND total_amount >= 0
    ),
    INDEX idx_purchase_orders_status (status),
    INDEX idx_purchase_orders_order_date (order_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS purchase_order_items (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    purchase_order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    ordered_quantity DECIMAL(19, 4) NOT NULL,
    received_quantity DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    unit_cost DECIMAL(19, 4) NOT NULL,
    line_total DECIMAL(19, 4) NOT NULL,
    CONSTRAINT fk_purchase_order_items_order
        FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders (id),
    CONSTRAINT fk_purchase_order_items_product
        FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT chk_purchase_order_items_quantities CHECK (
        ordered_quantity > 0 AND received_quantity >= 0
        AND received_quantity <= ordered_quantity
    ),
    CONSTRAINT chk_purchase_order_items_costs CHECK (
        unit_cost >= 0 AND line_total >= 0
    ),
    UNIQUE KEY uk_purchase_order_product (purchase_order_id, product_id)
) ENGINE=InnoDB;

ALTER TABLE purchase_orders ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE purchase_order_items ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE purchase_order_items ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE purchase_order_items ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;
ALTER TABLE purchase_orders ADD INDEX IF NOT EXISTS idx_purchase_orders_supplier_date (supplier_id, order_date);
ALTER TABLE purchase_orders ADD INDEX IF NOT EXISTS idx_purchase_orders_status_date (status, order_date);

CREATE TABLE IF NOT EXISTS goods_receipts (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    purchase_order_id BIGINT NOT NULL,
    received_by BIGINT NOT NULL,
    receipt_number VARCHAR(50) NOT NULL UNIQUE,
    received_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notes TEXT,
    CONSTRAINT fk_goods_receipts_order
        FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders (id),
    CONSTRAINT fk_goods_receipts_received_by
        FOREIGN KEY (received_by) REFERENCES users (id),
    INDEX idx_goods_receipts_received_at (received_at)
) ENGINE=InnoDB;

ALTER TABLE goods_receipts ADD COLUMN IF NOT EXISTS received_by_username VARCHAR(80);
ALTER TABLE goods_receipts ADD COLUMN IF NOT EXISTS status_after_receipt VARCHAR(24);
ALTER TABLE goods_receipts ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128);
ALTER TABLE goods_receipts ADD COLUMN IF NOT EXISTS request_hash VARCHAR(64);
ALTER TABLE goods_receipts ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE goods_receipts ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;
UPDATE goods_receipts gr
JOIN users u ON u.id = gr.received_by
SET gr.received_by_username = u.username
WHERE gr.received_by_username IS NULL;
UPDATE goods_receipts gr
JOIN purchase_orders po ON po.id = gr.purchase_order_id
SET gr.status_after_receipt = po.status
WHERE gr.status_after_receipt IS NULL;
ALTER TABLE goods_receipts MODIFY COLUMN received_by_username VARCHAR(80) NOT NULL;
ALTER TABLE goods_receipts MODIFY COLUMN status_after_receipt VARCHAR(24) NOT NULL;
ALTER TABLE goods_receipts ADD UNIQUE INDEX IF NOT EXISTS uk_goods_receipts_idempotency_key (idempotency_key);
ALTER TABLE goods_receipts ADD INDEX IF NOT EXISTS idx_goods_receipts_purchase_received (purchase_order_id, received_at);

CREATE TABLE IF NOT EXISTS goods_receipt_items (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    goods_receipt_id BIGINT NOT NULL,
    purchase_order_item_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity DECIMAL(19, 4) NOT NULL,
    unit_cost DECIMAL(19, 4) NOT NULL,
    batch_number VARCHAR(100),
    expiry_date DATE NULL,
    CONSTRAINT fk_goods_receipt_items_receipt
        FOREIGN KEY (goods_receipt_id) REFERENCES goods_receipts (id),
    CONSTRAINT fk_goods_receipt_items_order_item
        FOREIGN KEY (purchase_order_item_id) REFERENCES purchase_order_items (id),
    CONSTRAINT fk_goods_receipt_items_product
        FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT chk_goods_receipt_items_values CHECK (
        quantity > 0 AND unit_cost >= 0
    )
) ENGINE=InnoDB;

ALTER TABLE goods_receipt_items ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE goods_receipt_items ADD UNIQUE INDEX IF NOT EXISTS uk_goods_receipt_order_item (goods_receipt_id, purchase_order_item_id);

CREATE TABLE IF NOT EXISTS inventory_balances (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    product_id BIGINT NOT NULL UNIQUE,
    quantity_on_hand DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    quantity_reserved DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_inventory_balances_product
        FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT chk_inventory_balances_quantities CHECK (
        quantity_on_hand >= 0 AND quantity_reserved >= 0
        AND quantity_reserved <= quantity_on_hand
    )
) ENGINE=InnoDB;

ALTER TABLE inventory_balances ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS sales (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id BIGINT NULL,
    cashier_id BIGINT NOT NULL,
    invoice_number VARCHAR(50) NOT NULL UNIQUE,
    idempotency_key VARCHAR(128) NULL,
    request_hash CHAR(64) NULL,
    status ENUM('COMPLETED', 'PARTIALLY_RETURNED', 'RETURNED', 'CANCELLED')
        NOT NULL DEFAULT 'COMPLETED',
    payment_status ENUM('UNPAID', 'PARTIALLY_PAID', 'PAID') NOT NULL DEFAULT 'UNPAID',
    sale_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    subtotal DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    discount_amount DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    tax_amount DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    total_amount DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    amount_paid DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    amount_returned DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    amount_refunded DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    currency_code CHAR(3) NOT NULL DEFAULT 'USD',
    business_name_snapshot VARCHAR(180) NOT NULL DEFAULT '',
    business_address_snapshot VARCHAR(500),
    business_phone_snapshot VARCHAR(50),
    business_email_snapshot VARCHAR(180),
    customer_name_snapshot VARCHAR(180),
    customer_email_snapshot VARCHAR(255),
    customer_address_snapshot VARCHAR(500),
    notes TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_sales_customer
        FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_sales_cashier
        FOREIGN KEY (cashier_id) REFERENCES users (id),
    CONSTRAINT chk_sales_amounts CHECK (
        subtotal >= 0 AND discount_amount >= 0
        AND tax_amount >= 0 AND total_amount >= 0 AND amount_paid >= 0 AND amount_paid <= total_amount
    ),
    CONSTRAINT chk_sales_return_amounts CHECK (
        amount_returned >= 0 AND amount_returned <= total_amount
        AND amount_refunded >= 0 AND amount_refunded <= amount_paid
        AND amount_refunded <= amount_returned
    ),
    CONSTRAINT chk_sales_idempotency CHECK (
        (idempotency_key IS NULL AND request_hash IS NULL)
        OR (idempotency_key IS NOT NULL AND request_hash IS NOT NULL)
    ),
    INDEX idx_sales_sale_date (sale_date),
    INDEX idx_sales_status (status),
    INDEX idx_sales_customer_date (customer_id, sale_date),
    INDEX idx_sales_cashier_date (cashier_id, sale_date),
    INDEX idx_sales_status_date (status, sale_date),
    UNIQUE KEY uk_sales_idempotency_key (idempotency_key)
) ENGINE=InnoDB;

ALTER TABLE sales ADD COLUMN IF NOT EXISTS amount_returned DECIMAL(19, 4) NOT NULL DEFAULT 0.0000;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS amount_refunded DECIMAL(19, 4) NOT NULL DEFAULT 0.0000;

SET @sales_return_amounts_ddl = IF(
    EXISTS(
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
            AND table_name = 'sales'
            AND constraint_name = 'chk_sales_return_amounts'
    ),
    'SELECT 1',
    'ALTER TABLE sales ADD CONSTRAINT chk_sales_return_amounts CHECK (amount_returned >= 0 AND amount_returned <= total_amount AND amount_refunded >= 0 AND amount_refunded <= amount_paid AND amount_refunded <= amount_returned)'
);
PREPARE sales_return_amounts_stmt FROM @sales_return_amounts_ddl;
EXECUTE sales_return_amounts_stmt;
DEALLOCATE PREPARE sales_return_amounts_stmt;

CREATE TABLE IF NOT EXISTS sale_items (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sale_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_sku_snapshot VARCHAR(80) NOT NULL DEFAULT '',
    product_name_snapshot VARCHAR(180) NOT NULL DEFAULT '',
    quantity DECIMAL(19, 4) NOT NULL,
    unit_price DECIMAL(19, 4) NOT NULL,
    cost_price DECIMAL(19, 4) NOT NULL,
    discount_rate DECIMAL(7, 4) NOT NULL DEFAULT 0.0000,
    tax_rate DECIMAL(7, 4) NOT NULL DEFAULT 0.0000,
    line_subtotal DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    discount_amount DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    tax_amount DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    line_total DECIMAL(19, 4) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sale_items_sale
        FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT fk_sale_items_product
        FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT chk_sale_items_values CHECK (
        quantity > 0 AND unit_price >= 0 AND cost_price >= 0
        AND discount_rate BETWEEN 0 AND 100 AND tax_rate BETWEEN 0 AND 100
        AND line_subtotal >= 0 AND discount_amount >= 0 AND tax_amount >= 0 AND line_total >= 0
    ),
    UNIQUE KEY uk_sale_items_sale_product (sale_id, product_id),
    INDEX idx_sale_items_product (product_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS payments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sale_id BIGINT NOT NULL,
    recorded_by BIGINT NOT NULL,
    payment_method ENUM('CASH', 'CARD', 'BANK_TRANSFER', 'OTHER')
        NOT NULL DEFAULT 'CASH',
    amount DECIMAL(19, 4) NOT NULL,
    paid_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reference_number VARCHAR(100),
    idempotency_key VARCHAR(128) NULL,
    request_hash CHAR(64) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_payments_sale
        FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT fk_payments_recorded_by
        FOREIGN KEY (recorded_by) REFERENCES users (id),
    CONSTRAINT chk_payments_amount CHECK (amount > 0),
    CONSTRAINT chk_payments_idempotency CHECK (
        (idempotency_key IS NULL AND request_hash IS NULL)
        OR (idempotency_key IS NOT NULL AND request_hash IS NOT NULL)
    ),
    INDEX idx_payments_sale (sale_id),
    UNIQUE KEY uk_payments_idempotency_key (idempotency_key)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS sales_returns (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sale_id BIGINT NOT NULL,
    processed_by BIGINT NOT NULL,
    return_number VARCHAR(50) NOT NULL UNIQUE,
    status ENUM('COMPLETED', 'CANCELLED') NOT NULL DEFAULT 'COMPLETED',
    reason VARCHAR(255) NOT NULL,
    return_value_amount DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    idempotency_key VARCHAR(128) NULL,
    request_hash CHAR(64) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    returned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sales_returns_sale
        FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT fk_sales_returns_processed_by
        FOREIGN KEY (processed_by) REFERENCES users (id),
    CONSTRAINT chk_sales_returns_return_value CHECK (return_value_amount >= 0),
    CONSTRAINT chk_sales_returns_idempotency CHECK (
        (idempotency_key IS NULL AND request_hash IS NULL)
        OR (idempotency_key IS NOT NULL AND request_hash IS NOT NULL)
    ),
    INDEX idx_sales_returns_sale_date (sale_id, returned_at),
    UNIQUE INDEX uk_sales_returns_idempotency_key (idempotency_key)
) ENGINE=InnoDB;

SET @has_legacy_sales_return_value = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'sales_returns' AND column_name = 'refund_amount'
);
SET @legacy_sales_return_value_query = IF(
    @has_legacy_sales_return_value = 1,
    'SELECT EXISTS(SELECT 1 FROM sales_returns WHERE refund_amount <> 0) INTO @legacy_sales_return_value_nonzero',
    'SELECT 0 INTO @legacy_sales_return_value_nonzero'
);
PREPARE legacy_sales_return_value_stmt FROM @legacy_sales_return_value_query;
EXECUTE legacy_sales_return_value_stmt;
DEALLOCATE PREPARE legacy_sales_return_value_stmt;

SET @sales_return_rename_value_ddl = IF(
    @has_legacy_sales_return_value = 1 AND @legacy_sales_return_value_nonzero = 0
        AND NOT EXISTS(
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'sales_returns' AND column_name = 'return_value_amount'
        ),
    'ALTER TABLE sales_returns RENAME COLUMN refund_amount TO return_value_amount',
    'SELECT 1'
);
PREPARE sales_return_rename_value_stmt FROM @sales_return_rename_value_ddl;
EXECUTE sales_return_rename_value_stmt;
DEALLOCATE PREPARE sales_return_rename_value_stmt;

ALTER TABLE sales_returns ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128) NULL;
ALTER TABLE sales_returns ADD COLUMN IF NOT EXISTS request_hash CHAR(64) NULL;
ALTER TABLE sales_returns ADD COLUMN IF NOT EXISTS return_value_amount DECIMAL(19, 4) NOT NULL DEFAULT 0.0000;
ALTER TABLE sales_returns ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE sales_returns ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE sales_returns ADD UNIQUE INDEX IF NOT EXISTS uk_sales_returns_idempotency_key (idempotency_key);
ALTER TABLE sales_returns ADD INDEX IF NOT EXISTS idx_sales_returns_sale_date (sale_id, returned_at);
UPDATE sales_returns SET reason = 'Legacy return' WHERE reason IS NULL OR CHAR_LENGTH(TRIM(reason)) = 0;
ALTER TABLE sales_returns MODIFY COLUMN reason VARCHAR(255) NOT NULL;

SET @sales_returns_value_check_ddl = IF(
    EXISTS(
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
            AND table_name = 'sales_returns'
            AND constraint_name = 'chk_sales_returns_return_value'
    ),
    'SELECT 1',
    'ALTER TABLE sales_returns ADD CONSTRAINT chk_sales_returns_return_value CHECK (return_value_amount >= 0)'
);
PREPARE sales_returns_value_check_stmt FROM @sales_returns_value_check_ddl;
EXECUTE sales_returns_value_check_stmt;
DEALLOCATE PREPARE sales_returns_value_check_stmt;

SET @sales_returns_idempotency_check_ddl = IF(
    EXISTS(
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
            AND table_name = 'sales_returns'
            AND constraint_name = 'chk_sales_returns_idempotency'
    ),
    'SELECT 1',
    'ALTER TABLE sales_returns ADD CONSTRAINT chk_sales_returns_idempotency CHECK ((idempotency_key IS NULL AND request_hash IS NULL) OR (idempotency_key IS NOT NULL AND request_hash IS NOT NULL))'
);
PREPARE sales_returns_idempotency_check_stmt FROM @sales_returns_idempotency_check_ddl;
EXECUTE sales_returns_idempotency_check_stmt;
DEALLOCATE PREPARE sales_returns_idempotency_check_stmt;

SET @sales_returns_reason_check_ddl = IF(
    EXISTS(
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
            AND table_name = 'sales_returns'
            AND constraint_name = 'chk_sales_returns_reason'
    ),
    'SELECT 1',
    'ALTER TABLE sales_returns ADD CONSTRAINT chk_sales_returns_reason CHECK (CHAR_LENGTH(TRIM(reason)) > 0)'
);
PREPARE sales_returns_reason_check_stmt FROM @sales_returns_reason_check_ddl;
EXECUTE sales_returns_reason_check_stmt;
DEALLOCATE PREPARE sales_returns_reason_check_stmt;

CREATE TABLE IF NOT EXISTS sales_return_items (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sales_return_id BIGINT NOT NULL,
    sale_item_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity DECIMAL(19, 4) NOT NULL,
    previously_returned_quantity DECIMAL(19, 4) NOT NULL DEFAULT 0.0000,
    disposition ENUM('RESTOCK', 'DO_NOT_RESTOCK') NOT NULL DEFAULT 'DO_NOT_RESTOCK',
    return_value_amount DECIMAL(19, 4) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sales_return_items_return
        FOREIGN KEY (sales_return_id) REFERENCES sales_returns (id),
    CONSTRAINT fk_sales_return_items_sale_item
        FOREIGN KEY (sale_item_id) REFERENCES sale_items (id),
    CONSTRAINT fk_sales_return_items_product
        FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT chk_sales_return_items_values CHECK (
        quantity > 0 AND previously_returned_quantity >= 0 AND return_value_amount >= 0
    ),
    UNIQUE KEY uk_sales_return_items_return_sale_item (sales_return_id, sale_item_id),
    INDEX idx_sales_return_items_sale_item (sale_item_id)
) ENGINE=InnoDB;

SET @has_legacy_return_item_value = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'sales_return_items' AND column_name = 'refund_amount'
);
SET @legacy_return_item_value_query = IF(
    @has_legacy_return_item_value = 1,
    'SELECT EXISTS(SELECT 1 FROM sales_return_items WHERE refund_amount <> 0) INTO @legacy_return_item_value_nonzero',
    'SELECT 0 INTO @legacy_return_item_value_nonzero'
);
PREPARE legacy_return_item_value_stmt FROM @legacy_return_item_value_query;
EXECUTE legacy_return_item_value_stmt;
DEALLOCATE PREPARE legacy_return_item_value_stmt;

SET @sales_return_item_rename_value_ddl = IF(
    @has_legacy_return_item_value = 1 AND @legacy_return_item_value_nonzero = 0
        AND NOT EXISTS(
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'sales_return_items' AND column_name = 'return_value_amount'
        ),
    'ALTER TABLE sales_return_items RENAME COLUMN refund_amount TO return_value_amount',
    'SELECT 1'
);
PREPARE sales_return_item_rename_value_stmt FROM @sales_return_item_rename_value_ddl;
EXECUTE sales_return_item_rename_value_stmt;
DEALLOCATE PREPARE sales_return_item_rename_value_stmt;

ALTER TABLE sales_return_items ADD COLUMN IF NOT EXISTS previously_returned_quantity DECIMAL(19, 4) NOT NULL DEFAULT 0.0000;
ALTER TABLE sales_return_items ADD COLUMN IF NOT EXISTS disposition ENUM('RESTOCK', 'DO_NOT_RESTOCK') NOT NULL DEFAULT 'DO_NOT_RESTOCK';
ALTER TABLE sales_return_items ADD COLUMN IF NOT EXISTS return_value_amount DECIMAL(19, 4) NOT NULL DEFAULT 0.0000;
ALTER TABLE sales_return_items ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE sales_return_items ADD UNIQUE INDEX IF NOT EXISTS uk_sales_return_items_return_sale_item (sales_return_id, sale_item_id);
ALTER TABLE sales_return_items ADD INDEX IF NOT EXISTS idx_sales_return_items_sale_item (sale_item_id);

SET @sales_return_items_check_ddl = IF(
    EXISTS(
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
            AND table_name = 'sales_return_items'
            AND constraint_name = 'chk_sales_return_items_values_v2'
    ),
    'SELECT 1',
    'ALTER TABLE sales_return_items ADD CONSTRAINT chk_sales_return_items_values_v2 CHECK (quantity > 0 AND previously_returned_quantity >= 0 AND return_value_amount >= 0)'
);
PREPARE sales_return_items_check_stmt FROM @sales_return_items_check_ddl;
EXECUTE sales_return_items_check_stmt;
DEALLOCATE PREPARE sales_return_items_check_stmt;

CREATE TABLE IF NOT EXISTS sales_return_refunds (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sales_return_id BIGINT NOT NULL,
    processed_by BIGINT NOT NULL,
    refund_number VARCHAR(50) NOT NULL UNIQUE,
    payment_method ENUM('CASH', 'CARD', 'BANK_TRANSFER', 'OTHER') NOT NULL,
    amount DECIMAL(19, 4) NOT NULL,
    reference_number VARCHAR(100) NULL,
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    request_hash CHAR(64) NOT NULL,
    refunded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sales_return_refunds_return
        FOREIGN KEY (sales_return_id) REFERENCES sales_returns (id),
    CONSTRAINT fk_sales_return_refunds_processed_by
        FOREIGN KEY (processed_by) REFERENCES users (id),
    CONSTRAINT chk_sales_return_refunds_amount CHECK (amount > 0),
    INDEX idx_sales_return_refunds_return_date (sales_return_id, refunded_at, id)
) ENGINE=InnoDB;

UPDATE sales s
JOIN (
    SELECT sale_id, SUM(return_value_amount) AS return_total
    FROM sales_returns
    WHERE status = 'COMPLETED'
    GROUP BY sale_id
) totals ON totals.sale_id = s.id
SET s.amount_returned = totals.return_total
WHERE s.amount_returned = 0.0000;

UPDATE sales s
JOIN (
    SELECT r.sale_id, SUM(f.amount) AS refund_total
    FROM sales_return_refunds f
    JOIN sales_returns r ON r.id = f.sales_return_id
    WHERE r.status = 'COMPLETED'
    GROUP BY r.sale_id
) totals ON totals.sale_id = s.id
SET s.amount_refunded = totals.refund_total
WHERE s.amount_refunded = 0.0000;

CREATE TABLE IF NOT EXISTS stock_movements (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    performed_by BIGINT NOT NULL,
    movement_type ENUM(
        'PURCHASE_RECEIPT', 'SALE', 'SALE_RETURN',
        'ADJUSTMENT_IN', 'ADJUSTMENT_OUT'
    ) NOT NULL,
    quantity DECIMAL(19, 4) NOT NULL,
    quantity_before DECIMAL(19, 4) NOT NULL,
    quantity_after DECIMAL(19, 4) NOT NULL,
    reference_type VARCHAR(50),
    reference_id BIGINT,
    reason VARCHAR(255),
    idempotency_key VARCHAR(128) NULL,
    request_hash CHAR(64) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_stock_movements_product
        FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_stock_movements_performed_by
        FOREIGN KEY (performed_by) REFERENCES users (id),
    CONSTRAINT chk_stock_movements_values CHECK (
        quantity > 0 AND quantity_before >= 0 AND quantity_after >= 0
    ),
    CONSTRAINT chk_stock_movements_equation CHECK (
        (movement_type IN ('PURCHASE_RECEIPT', 'SALE_RETURN', 'ADJUSTMENT_IN')
            AND quantity_after = quantity_before + quantity)
        OR (movement_type IN ('SALE', 'ADJUSTMENT_OUT')
            AND quantity_after = quantity_before - quantity)
    ),
    CONSTRAINT chk_stock_movements_adjustment_reason CHECK (
        movement_type NOT IN ('ADJUSTMENT_IN', 'ADJUSTMENT_OUT')
        OR (reason IS NOT NULL AND CHAR_LENGTH(TRIM(reason)) > 0)
    ),
    CONSTRAINT chk_stock_movements_idempotency CHECK (
        (idempotency_key IS NULL AND request_hash IS NULL)
        OR (movement_type IN ('ADJUSTMENT_IN', 'ADJUSTMENT_OUT')
            AND idempotency_key IS NOT NULL AND request_hash IS NOT NULL)
    ),
    INDEX idx_stock_movements_product_date (product_id, created_at),
    INDEX idx_stock_movements_reference (reference_type, reference_id),
    INDEX idx_stock_movements_type_date (movement_type, created_at),
    UNIQUE INDEX uk_stock_movements_idempotency_key (idempotency_key)
) ENGINE=InnoDB;

ALTER TABLE stock_movements ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128) NULL;
ALTER TABLE stock_movements ADD COLUMN IF NOT EXISTS request_hash CHAR(64) NULL;
ALTER TABLE stock_movements ADD UNIQUE INDEX IF NOT EXISTS uk_stock_movements_idempotency_key (idempotency_key);

SET @stock_movement_equation_ddl = IF(
    EXISTS(
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
            AND table_name = 'stock_movements'
            AND constraint_name = 'chk_stock_movements_equation'
    ),
    'SELECT 1',
    'ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_equation CHECK ((movement_type IN (''PURCHASE_RECEIPT'', ''SALE_RETURN'', ''ADJUSTMENT_IN'') AND quantity_after = quantity_before + quantity) OR (movement_type IN (''SALE'', ''ADJUSTMENT_OUT'') AND quantity_after = quantity_before - quantity))'
);
PREPARE stock_movement_equation_stmt FROM @stock_movement_equation_ddl;
EXECUTE stock_movement_equation_stmt;
DEALLOCATE PREPARE stock_movement_equation_stmt;

SET @stock_movement_reason_ddl = IF(
    EXISTS(
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
            AND table_name = 'stock_movements'
            AND constraint_name = 'chk_stock_movements_adjustment_reason'
    ),
    'SELECT 1',
    'ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_adjustment_reason CHECK (movement_type NOT IN (''ADJUSTMENT_IN'', ''ADJUSTMENT_OUT'') OR (reason IS NOT NULL AND CHAR_LENGTH(TRIM(reason)) > 0))'
);
PREPARE stock_movement_reason_stmt FROM @stock_movement_reason_ddl;
EXECUTE stock_movement_reason_stmt;
DEALLOCATE PREPARE stock_movement_reason_stmt;

SET @stock_movement_idempotency_ddl = IF(
    EXISTS(
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
            AND table_name = 'stock_movements'
            AND constraint_name = 'chk_stock_movements_idempotency'
    ),
    'SELECT 1',
    'ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_idempotency CHECK ((idempotency_key IS NULL AND request_hash IS NULL) OR (movement_type IN (''ADJUSTMENT_IN'', ''ADJUSTMENT_OUT'') AND idempotency_key IS NOT NULL AND request_hash IS NOT NULL))'
);
PREPARE stock_movement_idempotency_stmt FROM @stock_movement_idempotency_ddl;
EXECUTE stock_movement_idempotency_stmt;
DEALLOCATE PREPARE stock_movement_idempotency_stmt;

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NULL,
    action VARCHAR(100) NOT NULL,
    entity_type VARCHAR(100) NOT NULL,
    entity_id BIGINT NULL,
    details JSON NULL,
    ip_address VARCHAR(45),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_logs_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX idx_audit_logs_entity (entity_type, entity_id),
    INDEX idx_audit_logs_created_at (created_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NULL,
    notification_type VARCHAR(80) NOT NULL,
    title VARCHAR(180) NOT NULL,
    message VARCHAR(500) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMP NULL,
    CONSTRAINT fk_notifications_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX idx_notifications_user_read (user_id, is_read),
    INDEX idx_notifications_created_at (created_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS business_settings (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    business_name VARCHAR(180) NOT NULL,
    address VARCHAR(500),
    phone VARCHAR(50),
    email VARCHAR(180),
    currency_code CHAR(3) NOT NULL DEFAULT 'USD',
    tax_rate DECIMAL(7, 4) NOT NULL DEFAULT 0.0000,
    invoice_prefix VARCHAR(20) NOT NULL DEFAULT 'INV',
    next_invoice_number BIGINT NOT NULL DEFAULT 1,
    reorder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_business_settings_tax_rate CHECK (tax_rate >= 0 AND tax_rate <= 100),
    CONSTRAINT chk_business_settings_invoice_number CHECK (next_invoice_number > 0)
) ENGINE=InnoDB;

INSERT INTO roles (name, description)
VALUES
    ('ADMIN', 'Full system administration access'),
    ('MANAGER', 'Business management and reporting access'),
    ('SALES_STAFF', 'Sales and customer transaction access'),
    ('INVENTORY_STAFF', 'Inventory and goods receiving access')
ON DUPLICATE KEY UPDATE description = VALUES(description);

INSERT INTO business_settings (business_name)
SELECT 'SmartStock Business'
WHERE NOT EXISTS (SELECT 1 FROM business_settings);

ALTER TABLE sales ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128) NULL;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS request_hash CHAR(64) NULL;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS payment_status ENUM('UNPAID', 'PARTIALLY_PAID', 'PAID') NOT NULL DEFAULT 'UNPAID';
ALTER TABLE sales ADD COLUMN IF NOT EXISTS amount_paid DECIMAL(19, 4) NOT NULL DEFAULT 0.0000;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS currency_code CHAR(3) NOT NULL DEFAULT 'USD';
ALTER TABLE sales ADD COLUMN IF NOT EXISTS business_name_snapshot VARCHAR(180) NULL;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS business_address_snapshot VARCHAR(500) NULL;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS business_phone_snapshot VARCHAR(50) NULL;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS business_email_snapshot VARCHAR(180) NULL;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS customer_name_snapshot VARCHAR(180) NULL;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS customer_email_snapshot VARCHAR(255) NULL;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS customer_address_snapshot VARCHAR(500) NULL;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE sales ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;
ALTER TABLE sales ADD UNIQUE INDEX IF NOT EXISTS uk_sales_idempotency_key (idempotency_key);
ALTER TABLE sales ADD INDEX IF NOT EXISTS idx_sales_customer_date (customer_id, sale_date);
ALTER TABLE sales ADD INDEX IF NOT EXISTS idx_sales_cashier_date (cashier_id, sale_date);
ALTER TABLE sales ADD INDEX IF NOT EXISTS idx_sales_status_date (status, sale_date);

ALTER TABLE sale_items ADD COLUMN IF NOT EXISTS product_sku_snapshot VARCHAR(80) NULL;
ALTER TABLE sale_items ADD COLUMN IF NOT EXISTS product_name_snapshot VARCHAR(180) NULL;
ALTER TABLE sale_items ADD COLUMN IF NOT EXISTS discount_rate DECIMAL(7, 4) NULL;
ALTER TABLE sale_items ADD COLUMN IF NOT EXISTS tax_rate DECIMAL(7, 4) NULL;
ALTER TABLE sale_items ADD COLUMN IF NOT EXISTS line_subtotal DECIMAL(19, 4) NULL;
ALTER TABLE sale_items ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE sale_items ADD UNIQUE INDEX IF NOT EXISTS uk_sale_items_sale_product (sale_id, product_id);

ALTER TABLE payments ADD COLUMN IF NOT EXISTS recorded_by BIGINT NULL;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128) NULL;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS request_hash CHAR(64) NULL;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE payments ADD UNIQUE INDEX IF NOT EXISTS uk_payments_idempotency_key (idempotency_key);

UPDATE sales s
JOIN (
    SELECT sale_id, SUM(amount) AS paid_amount
    FROM payments
    GROUP BY sale_id
) totals ON totals.sale_id = s.id
SET s.amount_paid = totals.paid_amount,
    s.payment_status = CASE
        WHEN totals.paid_amount = 0 THEN 'UNPAID'
        WHEN totals.paid_amount >= s.total_amount THEN 'PAID'
        ELSE 'PARTIALLY_PAID'
    END;

SET @sales_idempotency_check_sql = IF(
    EXISTS(SELECT 1 FROM information_schema.check_constraints
        WHERE constraint_schema = DATABASE() AND constraint_name = 'chk_sales_idempotency'),
    'SELECT 1',
    'ALTER TABLE sales ADD CONSTRAINT chk_sales_idempotency CHECK ((idempotency_key IS NULL AND request_hash IS NULL) OR (idempotency_key IS NOT NULL AND request_hash IS NOT NULL))'
);
PREPARE sales_idempotency_check_stmt FROM @sales_idempotency_check_sql;
EXECUTE sales_idempotency_check_stmt;
DEALLOCATE PREPARE sales_idempotency_check_stmt;

SET @sales_paid_check_sql = IF(
    EXISTS(SELECT 1 FROM information_schema.check_constraints
        WHERE constraint_schema = DATABASE() AND constraint_name = 'chk_sales_paid_range'),
    'SELECT 1',
    'ALTER TABLE sales ADD CONSTRAINT chk_sales_paid_range CHECK (amount_paid >= 0 AND amount_paid <= total_amount)'
);
PREPARE sales_paid_check_stmt FROM @sales_paid_check_sql;
EXECUTE sales_paid_check_stmt;
DEALLOCATE PREPARE sales_paid_check_stmt;

SET @sale_item_rates_check_sql = IF(
    EXISTS(SELECT 1 FROM information_schema.check_constraints
        WHERE constraint_schema = DATABASE() AND constraint_name = 'chk_sale_items_rates'),
    'SELECT 1',
    'ALTER TABLE sale_items ADD CONSTRAINT chk_sale_items_rates CHECK ((discount_rate IS NULL OR discount_rate BETWEEN 0 AND 100) AND (tax_rate IS NULL OR tax_rate BETWEEN 0 AND 100))'
);
PREPARE sale_item_rates_check_stmt FROM @sale_item_rates_check_sql;
EXECUTE sale_item_rates_check_stmt;
DEALLOCATE PREPARE sale_item_rates_check_stmt;

SET @payments_idempotency_check_sql = IF(
    EXISTS(SELECT 1 FROM information_schema.check_constraints
        WHERE constraint_schema = DATABASE() AND constraint_name = 'chk_payments_idempotency'),
    'SELECT 1',
    'ALTER TABLE payments ADD CONSTRAINT chk_payments_idempotency CHECK ((idempotency_key IS NULL AND request_hash IS NULL) OR (idempotency_key IS NOT NULL AND request_hash IS NOT NULL))'
);
PREPARE payments_idempotency_check_stmt FROM @payments_idempotency_check_sql;
EXECUTE payments_idempotency_check_stmt;
DEALLOCATE PREPARE payments_idempotency_check_stmt;

SET @payments_actor_fk_sql = IF(
    EXISTS(SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE() AND table_name = 'payments'
            AND constraint_name = 'fk_payments_recorded_by' AND constraint_type = 'FOREIGN KEY'),
    'SELECT 1',
    'ALTER TABLE payments ADD CONSTRAINT fk_payments_recorded_by FOREIGN KEY (recorded_by) REFERENCES users (id)'
);
PREPARE payments_actor_fk_stmt FROM @payments_actor_fk_sql;
EXECUTE payments_actor_fk_stmt;
DEALLOCATE PREPARE payments_actor_fk_stmt;

ALTER TABLE sales_returns ADD INDEX IF NOT EXISTS idx_sales_returns_status_returned_at (status, returned_at);
ALTER TABLE sales_return_refunds ADD INDEX IF NOT EXISTS idx_sales_return_refunds_refunded_at (refunded_at);
ALTER TABLE products ADD INDEX IF NOT EXISTS idx_products_active_category_name (is_active, category_id, name);
ALTER TABLE stock_movements ADD INDEX IF NOT EXISTS idx_stock_movements_created_id (created_at, id);

CREATE TABLE IF NOT EXISTS processed_kafka_events (
    event_id VARCHAR(64) PRIMARY KEY,
    topic VARCHAR(120) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    consumer_group VARCHAR(120) NOT NULL,
    aggregate_id VARCHAR(64) NULL,
    processed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_processed_kafka_events_topic_processed (topic, processed_at)
) ENGINE=InnoDB;

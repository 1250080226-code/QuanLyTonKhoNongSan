-- SQL Server 2019 design reference. Its DDL body matches Flyway V1,
-- which has been executed on isolated development/test databases.
-- Run only after explicitly selecting a NEW, EMPTY development database.
-- Does not create/drop a database or delete existing objects/data.
SET NOCOUNT ON;
SET XACT_ABORT ON;

IF DB_NAME() IN (N'master', N'model', N'msdb', N'tempdb')
    THROW 51000, N'Select a dedicated empty development database first.', 1;
IF OBJECT_ID(N'dbo.roles', N'U') IS NOT NULL
    THROW 51001, N'Existing schema detected. Use a reviewed migration instead.', 1;

BEGIN TRY
    BEGIN TRANSACTION;

    CREATE TABLE dbo.roles (
        role_code VARCHAR(32) NOT NULL CONSTRAINT PK_roles PRIMARY KEY,
        role_name NVARCHAR(100) NOT NULL,
        CONSTRAINT CK_roles_code CHECK (role_code IN ('ROLE_ADMIN', 'ROLE_WAREHOUSE_MANAGER', 'ROLE_STAFF'))
    );

    CREATE TABLE dbo.app_users (
        user_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_app_users PRIMARY KEY,
        username NVARCHAR(100) NOT NULL CONSTRAINT UQ_app_users_username UNIQUE,
        display_name NVARCHAR(150) NOT NULL,
        password_hash VARCHAR(255) NOT NULL,
        is_active BIT NOT NULL CONSTRAINT DF_users_active DEFAULT 1,
        token_version BIGINT NOT NULL CONSTRAINT DF_users_token_version DEFAULT 0,
        version_number BIGINT NOT NULL CONSTRAINT DF_users_version DEFAULT 0,
        created_at DATETIME2(3) NOT NULL CONSTRAINT DF_users_created DEFAULT SYSUTCDATETIME(),
        CONSTRAINT CK_users_versions CHECK (token_version >= 0 AND version_number >= 0),
        CONSTRAINT CK_users_username CHECK (LEN(LTRIM(RTRIM(username))) > 0)
    );

    CREATE TABLE dbo.user_roles (
        user_id BIGINT NOT NULL,
        role_code VARCHAR(32) NOT NULL,
        CONSTRAINT PK_user_roles PRIMARY KEY (user_id, role_code),
        CONSTRAINT FK_user_roles_user FOREIGN KEY (user_id) REFERENCES dbo.app_users(user_id),
        CONSTRAINT FK_user_roles_role FOREIGN KEY (role_code) REFERENCES dbo.roles(role_code)
    );

    CREATE TABLE dbo.warehouses (
        warehouse_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_warehouses PRIMARY KEY,
        warehouse_code NVARCHAR(40) NOT NULL CONSTRAINT UQ_warehouse_code UNIQUE,
        warehouse_name NVARCHAR(150) NOT NULL,
        is_active BIT NOT NULL CONSTRAINT DF_warehouse_active DEFAULT 1,
        version_number BIGINT NOT NULL CONSTRAINT DF_warehouse_version DEFAULT 0
    );

    CREATE TABLE dbo.user_warehouses (
        user_id BIGINT NOT NULL,
        warehouse_id BIGINT NOT NULL,
        CONSTRAINT PK_user_warehouses PRIMARY KEY (user_id, warehouse_id),
        CONSTRAINT FK_user_warehouses_user FOREIGN KEY (user_id) REFERENCES dbo.app_users(user_id),
        CONSTRAINT FK_user_warehouses_warehouse FOREIGN KEY (warehouse_id) REFERENCES dbo.warehouses(warehouse_id)
    );

    CREATE TABLE dbo.categories (
        category_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_categories PRIMARY KEY,
        category_code NVARCHAR(40) NOT NULL CONSTRAINT UQ_category_code UNIQUE,
        category_name NVARCHAR(150) NOT NULL,
        is_active BIT NOT NULL CONSTRAINT DF_category_active DEFAULT 1,
        version_number BIGINT NOT NULL CONSTRAINT DF_category_version DEFAULT 0
    );

    CREATE TABLE dbo.units (
        unit_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_units PRIMARY KEY,
        unit_code NVARCHAR(20) NOT NULL CONSTRAINT UQ_unit_code UNIQUE,
        unit_name NVARCHAR(100) NOT NULL,
        decimal_places TINYINT NOT NULL,
        is_active BIT NOT NULL CONSTRAINT DF_unit_active DEFAULT 1,
        version_number BIGINT NOT NULL CONSTRAINT DF_unit_version DEFAULT 0,
        CONSTRAINT CK_unit_precision CHECK (decimal_places BETWEEN 0 AND 3)
    );

    CREATE TABLE dbo.products (
        product_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_products PRIMARY KEY,
        product_code NVARCHAR(40) NOT NULL CONSTRAINT UQ_product_code UNIQUE,
        product_name NVARCHAR(200) NOT NULL,
        category_id BIGINT NOT NULL,
        unit_id BIGINT NOT NULL,
        issue_strategy VARCHAR(4) NOT NULL CONSTRAINT DF_product_strategy DEFAULT 'FEFO',
        safety_stock DECIMAL(19,3) NOT NULL CONSTRAINT DF_product_safety DEFAULT 0,
        storage_note NVARCHAR(500) NULL,
        is_active BIT NOT NULL CONSTRAINT DF_product_active DEFAULT 1,
        version_number BIGINT NOT NULL CONSTRAINT DF_product_version DEFAULT 0,
        CONSTRAINT FK_product_category FOREIGN KEY (category_id) REFERENCES dbo.categories(category_id),
        CONSTRAINT FK_product_unit FOREIGN KEY (unit_id) REFERENCES dbo.units(unit_id),
        CONSTRAINT CK_product_strategy CHECK (issue_strategy IN ('FEFO', 'FIFO')),
        CONSTRAINT CK_product_safety CHECK (safety_stock >= 0)
    );

    CREATE TABLE dbo.storage_locations (
        location_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_locations PRIMARY KEY,
        warehouse_id BIGINT NOT NULL,
        location_code NVARCHAR(40) NOT NULL,
        area_name NVARCHAR(100) NOT NULL,
        rack_name NVARCHAR(100) NOT NULL,
        tier_name NVARCHAR(100) NOT NULL,
        is_active BIT NOT NULL CONSTRAINT DF_location_active DEFAULT 1,
        version_number BIGINT NOT NULL CONSTRAINT DF_location_version DEFAULT 0,
        CONSTRAINT FK_location_warehouse FOREIGN KEY (warehouse_id) REFERENCES dbo.warehouses(warehouse_id),
        CONSTRAINT UQ_location_code UNIQUE (warehouse_id, location_code)
    );

    CREATE TABLE dbo.suppliers (
        supplier_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_suppliers PRIMARY KEY,
        supplier_code NVARCHAR(40) NOT NULL CONSTRAINT UQ_supplier_code UNIQUE,
        supplier_name NVARCHAR(200) NOT NULL,
        phone NVARCHAR(30) NULL,
        address NVARCHAR(300) NULL,
        is_active BIT NOT NULL CONSTRAINT DF_supplier_active DEFAULT 1,
        version_number BIGINT NOT NULL CONSTRAINT DF_supplier_version DEFAULT 0
    );

    CREATE TABLE dbo.customers (
        customer_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_customers PRIMARY KEY,
        customer_code NVARCHAR(40) NOT NULL CONSTRAINT UQ_customer_code UNIQUE,
        customer_name NVARCHAR(200) NOT NULL,
        phone NVARCHAR(30) NULL,
        address NVARCHAR(300) NULL,
        is_active BIT NOT NULL CONSTRAINT DF_customer_active DEFAULT 1,
        version_number BIGINT NOT NULL CONSTRAINT DF_customer_version DEFAULT 0
    );

    CREATE TABLE dbo.lots (
        lot_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_lots PRIMARY KEY,
        batch_code NVARCHAR(60) NOT NULL CONSTRAINT UQ_batch_code UNIQUE,
        product_id BIGINT NOT NULL,
        supplier_lot_code NVARCHAR(100) NULL,
        manufactured_date DATE NOT NULL,
        expiry_date DATE NOT NULL,
        quality_status VARCHAR(16) NOT NULL CONSTRAINT DF_lot_quality DEFAULT 'AVAILABLE',
        version_number BIGINT NOT NULL CONSTRAINT DF_lot_version DEFAULT 0,
        CONSTRAINT FK_lot_product FOREIGN KEY (product_id) REFERENCES dbo.products(product_id),
        CONSTRAINT CK_lot_dates CHECK (manufactured_date <= expiry_date),
        CONSTRAINT CK_lot_quality CHECK (quality_status IN ('AVAILABLE', 'QUARANTINED', 'DAMAGED'))
    );

    CREATE TABLE dbo.receipts (
        receipt_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_receipts PRIMARY KEY,
        receipt_code NVARCHAR(40) NOT NULL CONSTRAINT UQ_receipt_code UNIQUE,
        warehouse_id BIGINT NOT NULL,
        supplier_id BIGINT NOT NULL,
        status VARCHAR(10) NOT NULL CONSTRAINT DF_receipt_status DEFAULT 'DRAFT',
        note NVARCHAR(1000) NULL,
        created_by BIGINT NOT NULL,
        created_at DATETIME2(3) NOT NULL CONSTRAINT DF_receipt_created DEFAULT SYSUTCDATETIME(),
        posted_by BIGINT NULL,
        posted_at DATETIME2(3) NULL,
        version_number BIGINT NOT NULL CONSTRAINT DF_receipt_version DEFAULT 0,
        CONSTRAINT FK_receipt_warehouse FOREIGN KEY (warehouse_id) REFERENCES dbo.warehouses(warehouse_id),
        CONSTRAINT FK_receipt_supplier FOREIGN KEY (supplier_id) REFERENCES dbo.suppliers(supplier_id),
        CONSTRAINT FK_receipt_creator FOREIGN KEY (created_by) REFERENCES dbo.app_users(user_id),
        CONSTRAINT FK_receipt_poster FOREIGN KEY (posted_by) REFERENCES dbo.app_users(user_id),
        CONSTRAINT CK_receipt_status CHECK (status IN ('DRAFT', 'POSTED', 'CANCELLED')),
        CONSTRAINT CK_receipt_posted CHECK (
            (status = 'POSTED' AND posted_by IS NOT NULL AND posted_at IS NOT NULL)
            OR (status IN ('DRAFT', 'CANCELLED') AND posted_by IS NULL AND posted_at IS NULL)
        )
    );

    CREATE TABLE dbo.receipt_lines (
        receipt_line_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_receipt_lines PRIMARY KEY,
        receipt_id BIGINT NOT NULL,
        lot_id BIGINT NOT NULL CONSTRAINT UQ_receipt_line_lot UNIQUE,
        location_id BIGINT NOT NULL,
        quantity DECIMAL(19,3) NOT NULL,
        unit_cost DECIMAL(19,2) NOT NULL,
        CONSTRAINT FK_receipt_line_header FOREIGN KEY (receipt_id) REFERENCES dbo.receipts(receipt_id),
        CONSTRAINT FK_receipt_line_lot FOREIGN KEY (lot_id) REFERENCES dbo.lots(lot_id),
        CONSTRAINT FK_receipt_line_location FOREIGN KEY (location_id) REFERENCES dbo.storage_locations(location_id),
        CONSTRAINT CK_receipt_line_quantity CHECK (quantity > 0),
        CONSTRAINT CK_receipt_line_cost CHECK (unit_cost >= 0),
        CONSTRAINT UQ_receipt_line_source UNIQUE (receipt_line_id, lot_id, location_id)
    );

    CREATE TABLE dbo.inventory_balances (
        lot_id BIGINT NOT NULL,
        location_id BIGINT NOT NULL,
        quantity_on_hand DECIMAL(19,3) NOT NULL CONSTRAINT DF_balance_quantity DEFAULT 0,
        version_number BIGINT NOT NULL CONSTRAINT DF_balance_version DEFAULT 0,
        CONSTRAINT PK_inventory_balances PRIMARY KEY (lot_id, location_id),
        CONSTRAINT FK_balance_lot FOREIGN KEY (lot_id) REFERENCES dbo.lots(lot_id),
        CONSTRAINT FK_balance_location FOREIGN KEY (location_id) REFERENCES dbo.storage_locations(location_id),
        CONSTRAINT CK_balance_quantity CHECK (quantity_on_hand >= 0),
        CONSTRAINT CK_balance_version CHECK (version_number >= 0)
    );

    CREATE TABLE dbo.issues (
        issue_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_issues PRIMARY KEY,
        issue_code NVARCHAR(40) NOT NULL CONSTRAINT UQ_issue_code UNIQUE,
        warehouse_id BIGINT NOT NULL,
        customer_id BIGINT NOT NULL,
        allocation_mode VARCHAR(6) NOT NULL CONSTRAINT DF_issue_mode DEFAULT 'AUTO',
        manual_reason NVARCHAR(500) NULL,
        status VARCHAR(10) NOT NULL CONSTRAINT DF_issue_status DEFAULT 'DRAFT',
        note NVARCHAR(1000) NULL,
        created_by BIGINT NOT NULL,
        created_at DATETIME2(3) NOT NULL CONSTRAINT DF_issue_created DEFAULT SYSUTCDATETIME(),
        posted_by BIGINT NULL,
        posted_at DATETIME2(3) NULL,
        version_number BIGINT NOT NULL CONSTRAINT DF_issue_version DEFAULT 0,
        CONSTRAINT FK_issue_warehouse FOREIGN KEY (warehouse_id) REFERENCES dbo.warehouses(warehouse_id),
        CONSTRAINT FK_issue_customer FOREIGN KEY (customer_id) REFERENCES dbo.customers(customer_id),
        CONSTRAINT FK_issue_creator FOREIGN KEY (created_by) REFERENCES dbo.app_users(user_id),
        CONSTRAINT FK_issue_poster FOREIGN KEY (posted_by) REFERENCES dbo.app_users(user_id),
        CONSTRAINT CK_issue_mode CHECK (allocation_mode IN ('AUTO', 'MANUAL')),
        CONSTRAINT CK_issue_manual_reason CHECK (allocation_mode <> 'MANUAL' OR (manual_reason IS NOT NULL AND LEN(LTRIM(RTRIM(manual_reason))) > 0)),
        CONSTRAINT CK_issue_status CHECK (status IN ('DRAFT', 'POSTED', 'CANCELLED')),
        CONSTRAINT CK_issue_posted CHECK (
            (status = 'POSTED' AND posted_by IS NOT NULL AND posted_at IS NOT NULL)
            OR (status IN ('DRAFT', 'CANCELLED') AND posted_by IS NULL AND posted_at IS NULL)
        )
    );

    CREATE TABLE dbo.issue_lines (
        issue_line_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_issue_lines PRIMARY KEY,
        issue_id BIGINT NOT NULL,
        product_id BIGINT NOT NULL,
        requested_quantity DECIMAL(19,3) NOT NULL,
        CONSTRAINT FK_issue_line_header FOREIGN KEY (issue_id) REFERENCES dbo.issues(issue_id),
        CONSTRAINT FK_issue_line_product FOREIGN KEY (product_id) REFERENCES dbo.products(product_id),
        CONSTRAINT UQ_issue_line_product UNIQUE (issue_id, product_id),
        CONSTRAINT CK_issue_line_quantity CHECK (requested_quantity > 0)
    );

    CREATE TABLE dbo.issue_allocations (
        issue_allocation_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_issue_allocations PRIMARY KEY,
        issue_line_id BIGINT NOT NULL,
        lot_id BIGINT NOT NULL,
        location_id BIGINT NOT NULL,
        quantity DECIMAL(19,3) NOT NULL,
        observed_balance_version BIGINT NOT NULL,
        CONSTRAINT FK_allocation_line FOREIGN KEY (issue_line_id) REFERENCES dbo.issue_lines(issue_line_id),
        CONSTRAINT FK_allocation_balance FOREIGN KEY (lot_id, location_id) REFERENCES dbo.inventory_balances(lot_id, location_id),
        CONSTRAINT UQ_allocation_balance UNIQUE (issue_line_id, lot_id, location_id),
        CONSTRAINT UQ_allocation_source UNIQUE (issue_allocation_id, lot_id, location_id),
        CONSTRAINT CK_allocation_quantity CHECK (quantity > 0),
        CONSTRAINT CK_allocation_version CHECK (observed_balance_version >= 0)
    );

    CREATE TABLE dbo.stock_counts (
        stock_count_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_stock_counts PRIMARY KEY,
        stock_count_code NVARCHAR(40) NOT NULL CONSTRAINT UQ_stock_count_code UNIQUE,
        warehouse_id BIGINT NOT NULL,
        status VARCHAR(10) NOT NULL CONSTRAINT DF_count_status DEFAULT 'DRAFT',
        note NVARCHAR(1000) NULL,
        created_by BIGINT NOT NULL,
        created_at DATETIME2(3) NOT NULL CONSTRAINT DF_count_created DEFAULT SYSUTCDATETIME(),
        posted_by BIGINT NULL,
        posted_at DATETIME2(3) NULL,
        version_number BIGINT NOT NULL CONSTRAINT DF_count_version DEFAULT 0,
        CONSTRAINT FK_count_warehouse FOREIGN KEY (warehouse_id) REFERENCES dbo.warehouses(warehouse_id),
        CONSTRAINT FK_count_creator FOREIGN KEY (created_by) REFERENCES dbo.app_users(user_id),
        CONSTRAINT FK_count_poster FOREIGN KEY (posted_by) REFERENCES dbo.app_users(user_id),
        CONSTRAINT CK_count_status CHECK (status IN ('DRAFT', 'POSTED', 'CANCELLED')),
        CONSTRAINT CK_count_posted CHECK (
            (status = 'POSTED' AND posted_by IS NOT NULL AND posted_at IS NOT NULL)
            OR (status IN ('DRAFT', 'CANCELLED') AND posted_by IS NULL AND posted_at IS NULL)
        )
    );

    CREATE TABLE dbo.stock_count_lines (
        stock_count_line_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_stock_count_lines PRIMARY KEY,
        stock_count_id BIGINT NOT NULL,
        lot_id BIGINT NOT NULL,
        location_id BIGINT NOT NULL,
        book_quantity DECIMAL(19,3) NOT NULL,
        counted_quantity DECIMAL(19,3) NULL,
        snapshot_balance_version BIGINT NOT NULL,
        reason_code VARCHAR(16) NULL,
        reason NVARCHAR(500) NULL,
        CONSTRAINT FK_count_line_header FOREIGN KEY (stock_count_id) REFERENCES dbo.stock_counts(stock_count_id),
        CONSTRAINT FK_count_line_balance FOREIGN KEY (lot_id, location_id) REFERENCES dbo.inventory_balances(lot_id, location_id),
        CONSTRAINT UQ_count_line_balance UNIQUE (stock_count_id, lot_id, location_id),
        CONSTRAINT UQ_count_line_source UNIQUE (stock_count_line_id, lot_id, location_id),
        CONSTRAINT CK_count_line_quantity CHECK (book_quantity >= 0 AND (counted_quantity IS NULL OR counted_quantity >= 0)),
        CONSTRAINT CK_count_line_version CHECK (snapshot_balance_version >= 0),
        CONSTRAINT CK_count_line_reason_code CHECK (reason_code IS NULL OR reason_code IN ('NATURAL_LOSS', 'DAMAGED', 'EXPIRED', 'COUNT_ERROR', 'OTHER')),
        CONSTRAINT CK_count_line_reason_required CHECK (counted_quantity IS NULL OR counted_quantity = book_quantity OR reason_code IS NOT NULL),
        CONSTRAINT CK_count_line_positive_reason CHECK (counted_quantity IS NULL OR counted_quantity <= book_quantity OR reason_code IN ('COUNT_ERROR', 'OTHER')),
        CONSTRAINT CK_count_line_other_reason CHECK (reason_code IS NULL OR reason_code <> 'OTHER' OR (reason IS NOT NULL AND LEN(LTRIM(RTRIM(reason))) > 0))
    );

    -- Composite source foreign keys prevent a movement from referencing a
    -- valid source ID but a different lot/location. Delta equality and header
    -- state remain Service transaction invariants, verified by integration tests.
    CREATE TABLE dbo.stock_movements (
        movement_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_stock_movements PRIMARY KEY,
        lot_id BIGINT NOT NULL,
        location_id BIGINT NOT NULL,
        quantity_delta DECIMAL(19,3) NOT NULL,
        receipt_line_id BIGINT NULL,
        issue_allocation_id BIGINT NULL,
        stock_count_line_id BIGINT NULL,
        occurred_at DATETIME2(3) NOT NULL CONSTRAINT DF_movement_time DEFAULT SYSUTCDATETIME(),
        created_by BIGINT NOT NULL,
        CONSTRAINT FK_movement_balance FOREIGN KEY (lot_id, location_id) REFERENCES dbo.inventory_balances(lot_id, location_id),
        CONSTRAINT FK_movement_receipt FOREIGN KEY (receipt_line_id, lot_id, location_id) REFERENCES dbo.receipt_lines(receipt_line_id, lot_id, location_id),
        CONSTRAINT FK_movement_issue FOREIGN KEY (issue_allocation_id, lot_id, location_id) REFERENCES dbo.issue_allocations(issue_allocation_id, lot_id, location_id),
        CONSTRAINT FK_movement_count FOREIGN KEY (stock_count_line_id, lot_id, location_id) REFERENCES dbo.stock_count_lines(stock_count_line_id, lot_id, location_id),
        CONSTRAINT FK_movement_user FOREIGN KEY (created_by) REFERENCES dbo.app_users(user_id),
        CONSTRAINT CK_movement_nonzero CHECK (quantity_delta <> 0),
        CONSTRAINT CK_movement_source CHECK (
            (CASE WHEN receipt_line_id IS NULL THEN 0 ELSE 1 END)
          + (CASE WHEN issue_allocation_id IS NULL THEN 0 ELSE 1 END)
          + (CASE WHEN stock_count_line_id IS NULL THEN 0 ELSE 1 END) = 1
        ),
        CONSTRAINT CK_movement_sign CHECK (
            (receipt_line_id IS NOT NULL AND quantity_delta > 0)
            OR (issue_allocation_id IS NOT NULL AND quantity_delta < 0)
            OR stock_count_line_id IS NOT NULL
        )
    );

    CREATE INDEX IX_lot_fefo ON dbo.lots(product_id, expiry_date, lot_id) INCLUDE (quality_status);
    CREATE INDEX IX_balance_location ON dbo.inventory_balances(location_id, lot_id) INCLUDE (quantity_on_hand, version_number);
    CREATE INDEX IX_receipt_period ON dbo.receipts(warehouse_id, status, posted_at);
    CREATE INDEX IX_issue_period ON dbo.issues(warehouse_id, status, posted_at);
    CREATE INDEX IX_count_period ON dbo.stock_counts(warehouse_id, status, posted_at);
    CREATE INDEX IX_movement_history ON dbo.stock_movements(lot_id, location_id, occurred_at) INCLUDE (quantity_delta);
    CREATE UNIQUE INDEX UX_movement_receipt ON dbo.stock_movements(receipt_line_id) WHERE receipt_line_id IS NOT NULL;
    CREATE UNIQUE INDEX UX_movement_issue ON dbo.stock_movements(issue_allocation_id) WHERE issue_allocation_id IS NOT NULL;
    CREATE UNIQUE INDEX UX_movement_count ON dbo.stock_movements(stock_count_line_id) WHERE stock_count_line_id IS NOT NULL;

    INSERT INTO dbo.roles(role_code, role_name) VALUES
        ('ROLE_ADMIN', N'Quản trị viên'),
        ('ROLE_WAREHOUSE_MANAGER', N'Quản lý kho'),
        ('ROLE_STAFF', N'Nhân viên kho');

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;

CREATE TABLE dbo.receipt_finance_openings (
    opening_id BIGINT IDENTITY NOT NULL PRIMARY KEY,
    receipt_id BIGINT NOT NULL REFERENCES dbo.receipts(receipt_id),
    revision_number BIGINT NOT NULL CHECK(revision_number>0),
    paid_amount DECIMAL(38,2) NOT NULL CHECK(paid_amount>=0),
    opening_date DATE NOT NULL,
    reason NVARCHAR(500) NOT NULL,
    created_by BIGINT NOT NULL REFERENCES dbo.app_users(user_id),
    created_at DATETIME2(3) NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT UQ_receipt_opening_revision UNIQUE(receipt_id,revision_number)
);
CREATE TABLE dbo.supplier_payments (
    payment_id BIGINT IDENTITY NOT NULL PRIMARY KEY,
    warehouse_id BIGINT NOT NULL REFERENCES dbo.warehouses(warehouse_id),
    supplier_id BIGINT NOT NULL REFERENCES dbo.suppliers(supplier_id),
    payment_kind VARCHAR(8) NOT NULL CHECK(payment_kind IN ('PAYMENT','REVERSAL')),
    total_amount DECIMAL(38,2) NOT NULL CHECK(total_amount>0),
    payment_date DATE NOT NULL,
    method VARCHAR(13) NOT NULL CHECK(method IN ('CASH','BANK_TRANSFER')),
    reference NVARCHAR(100) NULL,
    note NVARCHAR(500) NULL,
    reversal_of BIGINT NULL REFERENCES dbo.supplier_payments(payment_id),
    created_by BIGINT NOT NULL REFERENCES dbo.app_users(user_id),
    created_at DATETIME2(3) NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT CK_payment_reversal CHECK((payment_kind='PAYMENT' AND reversal_of IS NULL) OR (payment_kind='REVERSAL' AND reversal_of IS NOT NULL))
);
CREATE UNIQUE INDEX UQ_payment_reversal ON dbo.supplier_payments(reversal_of) WHERE reversal_of IS NOT NULL;
CREATE INDEX IX_supplier_payments_warehouse ON dbo.supplier_payments(warehouse_id,payment_id DESC);
CREATE TABLE dbo.supplier_payment_lines (
    payment_id BIGINT NOT NULL REFERENCES dbo.supplier_payments(payment_id),
    receipt_id BIGINT NOT NULL REFERENCES dbo.receipts(receipt_id),
    amount DECIMAL(38,2) NOT NULL CHECK(amount>0),
    CONSTRAINT PK_supplier_payment_lines PRIMARY KEY(payment_id,receipt_id)
);
CREATE INDEX IX_supplier_payment_receipt ON dbo.supplier_payment_lines(receipt_id,payment_id);
CREATE TABLE dbo.finance_commands (
    user_id BIGINT NOT NULL REFERENCES dbo.app_users(user_id),
    operation VARCHAR(16) NOT NULL CHECK(operation IN ('OPENING','PAYMENT','REVERSAL','SALE')),
    key_hash BINARY(32) NOT NULL,
    request_hash BINARY(32) NOT NULL,
    result_id BIGINT NOT NULL,
    created_at DATETIME2(3) NOT NULL DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_finance_commands PRIMARY KEY(user_id,operation,key_hash)
);
GO
CREATE VIEW dbo.v_receipt_payables AS
SELECT r.receipt_id,r.receipt_code,r.warehouse_id,r.supplier_id,s.supplier_name,r.posted_at,
       gross.gross_amount,o.opening_id,o.revision_number,o.paid_amount,o.opening_date,
       COALESCE(p.net_paid,CONVERT(DECIMAL(38,2),0)) AS net_paid,
       CASE WHEN o.opening_id IS NOT NULL THEN gross.gross_amount-o.paid_amount-COALESCE(p.net_paid,0) END AS outstanding
FROM dbo.receipts r JOIN dbo.suppliers s ON s.supplier_id=r.supplier_id
CROSS APPLY(SELECT CONVERT(DECIMAL(38,2),SUM(ROUND(CONVERT(DECIMAL(19,3),l.quantity)*CONVERT(DECIMAL(18,2),l.unit_cost),2))) AS gross_amount FROM dbo.receipt_lines l WHERE l.receipt_id=r.receipt_id) gross
OUTER APPLY(SELECT TOP(1) opening_id,revision_number,paid_amount,opening_date FROM dbo.receipt_finance_openings o WHERE o.receipt_id=r.receipt_id ORDER BY revision_number DESC) o
OUTER APPLY(SELECT SUM(CASE WHEN p.payment_kind='PAYMENT' THEN l.amount ELSE -l.amount END) AS net_paid FROM dbo.supplier_payment_lines l JOIN dbo.supplier_payments p ON p.payment_id=l.payment_id WHERE l.receipt_id=r.receipt_id) p
WHERE r.status='POSTED';

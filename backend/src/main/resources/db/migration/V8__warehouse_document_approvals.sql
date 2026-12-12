CREATE TABLE dbo.warehouse_approval_policies (
    warehouse_id BIGINT NOT NULL PRIMARY KEY REFERENCES dbo.warehouses(warehouse_id),
    receipt_limit DECIMAL(38,2) NULL CHECK(receipt_limit>=0),
    issue_limit DECIMAL(38,2) NULL CHECK(issue_limit>=0),
    version_number BIGINT NOT NULL,
    updated_by BIGINT NOT NULL REFERENCES dbo.app_users(user_id),
    updated_at DATETIME2(3) NOT NULL DEFAULT SYSUTCDATETIME()
);
CREATE TABLE dbo.document_approvals (
    approval_id BIGINT IDENTITY NOT NULL PRIMARY KEY,
    warehouse_id BIGINT NOT NULL REFERENCES dbo.warehouses(warehouse_id),
    receipt_id BIGINT NULL REFERENCES dbo.receipts(receipt_id),
    issue_id BIGINT NULL REFERENCES dbo.issues(issue_id),
    document_version BIGINT NOT NULL,
    policy_version BIGINT NOT NULL,
    maximum_value DECIMAL(38,2) NOT NULL CHECK(maximum_value>=0),
    state VARCHAR(10) NOT NULL DEFAULT 'PENDING' CHECK(state IN ('PENDING','APPROVED','REJECTED')),
    requested_by BIGINT NOT NULL REFERENCES dbo.app_users(user_id),
    requested_at DATETIME2(3) NOT NULL DEFAULT SYSUTCDATETIME(),
    decided_by BIGINT NULL REFERENCES dbo.app_users(user_id),
    decided_at DATETIME2(3) NULL,
    reason NVARCHAR(500) NULL,
    version_number BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT CK_approval_document CHECK((receipt_id IS NOT NULL AND issue_id IS NULL) OR (receipt_id IS NULL AND issue_id IS NOT NULL)),
    CONSTRAINT CK_approval_decision CHECK((state='PENDING' AND decided_by IS NULL AND decided_at IS NULL) OR (state<>'PENDING' AND decided_by IS NOT NULL AND decided_at IS NOT NULL AND reason IS NOT NULL))
);
CREATE INDEX IX_approvals_receipt ON dbo.document_approvals(receipt_id,approval_id DESC);
CREATE INDEX IX_approvals_issue ON dbo.document_approvals(issue_id,approval_id DESC);
CREATE INDEX IX_approvals_warehouse ON dbo.document_approvals(warehouse_id,approval_id DESC);
ALTER TABLE dbo.receipts ADD posting_approval_id BIGINT NULL REFERENCES dbo.document_approvals(approval_id);
ALTER TABLE dbo.issues ADD posting_approval_id BIGINT NULL REFERENCES dbo.document_approvals(approval_id);

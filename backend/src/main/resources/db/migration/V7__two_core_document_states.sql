-- Keep withdrawn drafts and all lines. Legacy audit fields remain unknown.
ALTER TABLE dbo.receipts ADD
    is_cancelled BIT NOT NULL CONSTRAINT DF_receipt_cancelled DEFAULT 0,
    cancelled_by BIGINT NULL CONSTRAINT FK_receipt_canceller REFERENCES dbo.app_users(user_id),
    cancelled_at DATETIME2(3) NULL;
ALTER TABLE dbo.issues ADD
    is_cancelled BIT NOT NULL CONSTRAINT DF_issue_cancelled DEFAULT 0,
    cancelled_by BIGINT NULL CONSTRAINT FK_issue_canceller REFERENCES dbo.app_users(user_id),
    cancelled_at DATETIME2(3) NULL;
ALTER TABLE dbo.stock_counts ADD
    is_cancelled BIT NOT NULL CONSTRAINT DF_count_cancelled DEFAULT 0,
    cancelled_by BIGINT NULL CONSTRAINT FK_count_canceller REFERENCES dbo.app_users(user_id),
    cancelled_at DATETIME2(3) NULL;
GO
UPDATE dbo.receipts SET status='DRAFT',is_cancelled=1 WHERE status='CANCELLED';
UPDATE dbo.issues SET status='DRAFT',is_cancelled=1 WHERE status='CANCELLED';
UPDATE dbo.stock_counts SET status='DRAFT',is_cancelled=1 WHERE status='CANCELLED';
ALTER TABLE dbo.receipts DROP CONSTRAINT CK_receipt_status,CK_receipt_posted;
ALTER TABLE dbo.issues DROP CONSTRAINT CK_issue_status,CK_issue_posted;
ALTER TABLE dbo.stock_counts DROP CONSTRAINT CK_count_status,CK_count_posted;
GO
ALTER TABLE dbo.receipts ADD
    CONSTRAINT CK_receipt_status CHECK(status IN ('DRAFT','POSTED')),
    CONSTRAINT CK_receipt_posted CHECK(
        (status='POSTED' AND posted_by IS NOT NULL AND posted_at IS NOT NULL AND is_cancelled=0) OR
        (status='DRAFT' AND posted_by IS NULL AND posted_at IS NULL)),
    CONSTRAINT CK_receipt_cancellation CHECK(
        (is_cancelled=0 AND cancelled_by IS NULL AND cancelled_at IS NULL) OR
        (is_cancelled=1 AND status='DRAFT' AND
         ((cancelled_by IS NULL AND cancelled_at IS NULL) OR (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL))));
ALTER TABLE dbo.issues ADD
    CONSTRAINT CK_issue_status CHECK(status IN ('DRAFT','POSTED')),
    CONSTRAINT CK_issue_posted CHECK(
        (status='POSTED' AND posted_by IS NOT NULL AND posted_at IS NOT NULL AND is_cancelled=0) OR
        (status='DRAFT' AND posted_by IS NULL AND posted_at IS NULL)),
    CONSTRAINT CK_issue_cancellation CHECK(
        (is_cancelled=0 AND cancelled_by IS NULL AND cancelled_at IS NULL) OR
        (is_cancelled=1 AND status='DRAFT' AND
         ((cancelled_by IS NULL AND cancelled_at IS NULL) OR (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL))));
ALTER TABLE dbo.stock_counts ADD
    CONSTRAINT CK_count_status CHECK(status IN ('DRAFT','POSTED')),
    CONSTRAINT CK_count_posted CHECK(
        (status='POSTED' AND posted_by IS NOT NULL AND posted_at IS NOT NULL AND is_cancelled=0) OR
        (status='DRAFT' AND posted_by IS NULL AND posted_at IS NULL)),
    CONSTRAINT CK_count_cancellation CHECK(
        (is_cancelled=0 AND cancelled_by IS NULL AND cancelled_at IS NULL) OR
        (is_cancelled=1 AND status='DRAFT' AND
         ((cancelled_by IS NULL AND cancelled_at IS NULL) OR (cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL))));

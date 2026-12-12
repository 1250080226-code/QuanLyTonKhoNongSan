-- A request record commits with the document, never before it.
CREATE TABLE dbo.document_creation_keys (
    user_id BIGINT NOT NULL,
    operation VARCHAR(10) NOT NULL,
    key_hash BINARY(32) NOT NULL,
    request_hash BINARY(32) NOT NULL,
    receipt_id BIGINT NULL,
    issue_id BIGINT NULL,
    stock_count_id BIGINT NULL,
    created_at DATETIME2(7) NOT NULL CONSTRAINT DF_creation_key_created DEFAULT SYSUTCDATETIME(),
    CONSTRAINT PK_document_creation_keys PRIMARY KEY (user_id,operation,key_hash),
    CONSTRAINT FK_creation_key_user FOREIGN KEY (user_id) REFERENCES dbo.app_users(user_id),
    CONSTRAINT FK_creation_key_receipt FOREIGN KEY (receipt_id) REFERENCES dbo.receipts(receipt_id),
    CONSTRAINT FK_creation_key_issue FOREIGN KEY (issue_id) REFERENCES dbo.issues(issue_id),
    CONSTRAINT FK_creation_key_count FOREIGN KEY (stock_count_id) REFERENCES dbo.stock_counts(stock_count_id),
    CONSTRAINT CK_creation_key_document CHECK (
        (operation='RECEIPT' AND receipt_id IS NOT NULL AND issue_id IS NULL AND stock_count_id IS NULL) OR
        (operation='ISSUE' AND issue_id IS NOT NULL AND receipt_id IS NULL AND stock_count_id IS NULL) OR
        (operation='COUNT' AND stock_count_id IS NOT NULL AND receipt_id IS NULL AND issue_id IS NULL)
    )
);

-- Append-only application audit. Existing lots retain AVAILABLE and their quantities.
CREATE TABLE dbo.lot_quality_changes (
    change_id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_lot_quality_changes PRIMARY KEY,
    lot_id BIGINT NOT NULL,
    warehouse_id BIGINT NOT NULL,
    previous_status VARCHAR(16) NOT NULL,
    quality_status VARCHAR(16) NOT NULL,
    reason NVARCHAR(500) NOT NULL,
    changed_by BIGINT NOT NULL,
    changed_at DATETIME2(3) NOT NULL CONSTRAINT DF_quality_changed DEFAULT SYSUTCDATETIME(),
    CONSTRAINT FK_quality_lot FOREIGN KEY(lot_id) REFERENCES dbo.lots(lot_id),
    CONSTRAINT FK_quality_warehouse FOREIGN KEY(warehouse_id) REFERENCES dbo.warehouses(warehouse_id),
    CONSTRAINT FK_quality_user FOREIGN KEY(changed_by) REFERENCES dbo.app_users(user_id),
    CONSTRAINT CK_quality_previous CHECK(previous_status IN ('AVAILABLE','QUARANTINED','DAMAGED')),
    CONSTRAINT CK_quality_status CHECK(quality_status IN ('AVAILABLE','QUARANTINED','DAMAGED')),
    CONSTRAINT CK_quality_reason CHECK(LEN(LTRIM(RTRIM(reason)))>0),
    CONSTRAINT CK_quality_change CHECK(previous_status<>quality_status)
);
CREATE INDEX IX_quality_lot_history ON dbo.lot_quality_changes(lot_id,change_id DESC);

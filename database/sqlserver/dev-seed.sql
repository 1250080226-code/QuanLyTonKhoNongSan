-- Optional development fixture. Never run against an unrelated database.
SET XACT_ABORT ON;
IF DB_NAME() <> N'NongSanInventoryDev'
    THROW 51030, 'This fixture is only for the named development database.', 1;
IF NOT EXISTS (
    SELECT 1 FROM sys.extended_properties
    WHERE class=0 AND name=N'NongSanProject' AND CONVERT(nvarchar(100),value)=N'QuanLyTonKhoNongSan'
)
    THROW 51031, 'Development database ownership marker is missing.', 1;

IF NOT EXISTS (SELECT 1 FROM dbo.kho WHERE ma_kho=N'DEMO01')
    INSERT INTO dbo.kho(ma_kho,ten_kho)
    VALUES (N'DEMO01',N'Kho nông sản thử nghiệm');

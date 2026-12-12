-- Scope explicitly narrowed by the project owner to warehouse operations.
-- A verified COPY_ONLY backup is required before upgrading an existing DB.
SET XACT_ABORT ON;
DROP VIEW IF EXISTS dbo.v_cong_no_phieu_nhap;
DROP VIEW IF EXISTS dbo.v_doanh_thu_phieu_xuat;
DECLARE @retired TABLE (name sysname PRIMARY KEY);
INSERT @retired VALUES(N'han_muc_phe_duyet_kho'),(N'phe_duyet_chung_tu'),
 (N'doi_chieu_cong_no_dau_ky'),(N'thanh_toan_nha_cung_cap'),(N'chi_tiet_thanh_toan'),
 (N'phien_ban_ban_hang'),(N'gia_ban_chi_tiet_xuat'),(N'lenh_tai_chinh');
IF (SELECT COUNT(*) FROM sys.tables WHERE name IN (SELECT name FROM @retired) AND schema_id=SCHEMA_ID('dbo'))<>8
 THROW 51070,'Schema khong phu hop de thu gon pham vi V15.',1;
DECLARE @sql nvarchar(max)=N'';
SELECT @sql+=N'ALTER TABLE '+QUOTENAME(SCHEMA_NAME(t.schema_id))+N'.'+QUOTENAME(t.name)+N' DROP CONSTRAINT '+QUOTENAME(f.name)+N';'
 FROM sys.foreign_keys f JOIN sys.tables t ON t.object_id=f.parent_object_id
 WHERE f.parent_object_id IN (SELECT object_id FROM sys.tables WHERE name IN (SELECT name FROM @retired) AND schema_id=SCHEMA_ID('dbo'))
 OR f.referenced_object_id IN (SELECT object_id FROM sys.tables WHERE name IN (SELECT name FROM @retired) AND schema_id=SCHEMA_ID('dbo'));
EXEC sys.sp_executesql @sql;
ALTER TABLE dbo.phieu_nhap DROP COLUMN phe_duyet_ghi_so_id;
ALTER TABLE dbo.phieu_xuat DROP COLUMN phe_duyet_ghi_so_id;
DROP TABLE dbo.han_muc_phe_duyet_kho,dbo.phe_duyet_chung_tu,dbo.doi_chieu_cong_no_dau_ky,
 dbo.chi_tiet_thanh_toan,dbo.thanh_toan_nha_cung_cap,dbo.gia_ban_chi_tiet_xuat,
 dbo.phien_ban_ban_hang,dbo.lenh_tai_chinh;

-- Run through Flyway in its transaction, after a verified backup.
-- Every product/supplier has at most one image; preserve the bytes and versions.
SET XACT_ABORT ON;

IF OBJECT_ID(N'dbo.anh_san_pham',N'U') IS NULL
    OR OBJECT_ID(N'dbo.anh_nha_cung_cap',N'U') IS NULL
    OR COL_LENGTH(N'dbo.san_pham',N'du_lieu_anh') IS NOT NULL
    OR COL_LENGTH(N'dbo.nha_cung_cap',N'du_lieu_anh') IS NOT NULL
    THROW 51050,'Trang thai CSDL khong phu hop cho V14.',1;

ALTER TABLE dbo.san_pham ADD du_lieu_anh VARBINARY(MAX) NULL;
ALTER TABLE dbo.nha_cung_cap ADD du_lieu_anh VARBINARY(MAX) NULL;
GO

UPDATE p SET du_lieu_anh=i.du_lieu_anh
FROM dbo.san_pham p WITH(TABLOCKX,HOLDLOCK)
JOIN dbo.anh_san_pham i WITH(TABLOCKX,HOLDLOCK) ON i.san_pham_id=p.san_pham_id;
IF @@ROWCOUNT<>(SELECT COUNT_BIG(*) FROM dbo.anh_san_pham)
    THROW 51051,'Khong sao chep du anh san pham.',1;

UPDATE s SET du_lieu_anh=i.du_lieu_anh
FROM dbo.nha_cung_cap s WITH(TABLOCKX,HOLDLOCK)
JOIN dbo.anh_nha_cung_cap i WITH(TABLOCKX,HOLDLOCK) ON i.nha_cung_cap_id=s.nha_cung_cap_id;
IF @@ROWCOUNT<>(SELECT COUNT_BIG(*) FROM dbo.anh_nha_cung_cap)
    THROW 51051,'Khong sao chep du anh nha cung cap.',1;

IF EXISTS(SELECT 1 FROM dbo.anh_san_pham i JOIN dbo.san_pham p ON p.san_pham_id=i.san_pham_id
    WHERE ISNULL(DATALENGTH(p.du_lieu_anh),-1)<>DATALENGTH(i.du_lieu_anh)
       OR HASHBYTES('SHA2_256',p.du_lieu_anh)<>HASHBYTES('SHA2_256',i.du_lieu_anh))
    THROW 51052,'Doi chieu anh san pham khong khop.',1;
IF EXISTS(SELECT 1 FROM dbo.anh_nha_cung_cap i JOIN dbo.nha_cung_cap s ON s.nha_cung_cap_id=i.nha_cung_cap_id
    WHERE ISNULL(DATALENGTH(s.du_lieu_anh),-1)<>DATALENGTH(i.du_lieu_anh)
       OR HASHBYTES('SHA2_256',s.du_lieu_anh)<>HASHBYTES('SHA2_256',i.du_lieu_anh))
    THROW 51052,'Doi chieu anh nha cung cap khong khop.',1;
IF EXISTS(SELECT 1 FROM dbo.san_pham WHERE co_anh=1 AND du_lieu_anh IS NULL)
    OR EXISTS(SELECT 1 FROM dbo.nha_cung_cap WHERE co_anh=1 AND du_lieu_anh IS NULL)
    THROW 51053,'Co ban ghi khai bao co anh nhung thieu du lieu.',1;

ALTER TABLE dbo.san_pham ADD CONSTRAINT CK_san_pham_du_lieu_anh
    CHECK(du_lieu_anh IS NULL OR DATALENGTH(du_lieu_anh) BETWEEN 1 AND 2097152);
ALTER TABLE dbo.nha_cung_cap ADD CONSTRAINT CK_nha_cung_cap_du_lieu_anh
    CHECK(du_lieu_anh IS NULL OR DATALENGTH(du_lieu_anh) BETWEEN 1 AND 2097152);

DROP TABLE dbo.anh_san_pham;
DROP TABLE dbo.anh_nha_cung_cap;

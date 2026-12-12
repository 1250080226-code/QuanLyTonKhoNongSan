-- Consolidated warehouse model; execute only through transactional Flyway.
SET XACT_ABORT ON;
IF OBJECT_ID(N'dbo.phieu_kho') IS NOT NULL OR OBJECT_ID(N'dbo.doi_tac') IS NOT NULL
 THROW 51071,'Schema khong phu hop cho V16.',1;

CREATE TABLE dbo.doi_tac(
 doi_tac_id bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_doi_tac PRIMARY KEY,
 loai_doi_tac varchar(3) NOT NULL,
 ma_doi_tac nvarchar(40) NOT NULL,
 ten_doi_tac nvarchar(200) NOT NULL,
 so_dien_thoai nvarchar(30) NULL,
 dia_chi nvarchar(300) NULL,
 dang_hoat_dong bit NOT NULL CONSTRAINT DF_doi_tac_active DEFAULT 1,
 phien_ban bigint NOT NULL CONSTRAINT DF_doi_tac_version DEFAULT 0,
 co_anh bit NOT NULL CONSTRAINT DF_doi_tac_image DEFAULT 0,
 phien_ban_anh bigint NOT NULL CONSTRAINT DF_doi_tac_image_version DEFAULT 0,
 du_lieu_anh varbinary(max) NULL,
 CONSTRAINT UQ_doi_tac_code UNIQUE(loai_doi_tac,ma_doi_tac),
 CONSTRAINT UQ_doi_tac_kind UNIQUE(doi_tac_id,loai_doi_tac),
 CONSTRAINT CK_doi_tac_kind CHECK(loai_doi_tac IN('NCC','KH')),
 CONSTRAINT CK_doi_tac_versions CHECK(phien_ban>=0 AND phien_ban_anh>=0),
 CONSTRAINT CK_doi_tac_image CHECK((du_lieu_anh IS NULL OR DATALENGTH(du_lieu_anh) BETWEEN 1 AND 2097152)
  AND (loai_doi_tac='NCC' OR (co_anh=0 AND phien_ban_anh=0 AND du_lieu_anh IS NULL)))
);
CREATE TABLE dbo.phieu_kho(
 phieu_id bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_phieu_kho PRIMARY KEY,
 loai_phieu varchar(8) NOT NULL,
 ma_phieu nvarchar(40) NOT NULL CONSTRAINT UQ_phieu_kho_code UNIQUE,
 kho_id bigint NOT NULL,
 doi_tac_id bigint NULL,
 loai_doi_tac varchar(3) NULL,
 trang_thai varchar(10) NOT NULL CONSTRAINT DF_phieu_kho_status DEFAULT 'DRAFT',
 ghi_chu nvarchar(1000) NULL,
 nguoi_tao bigint NOT NULL,
 thoi_diem_tao datetime2 NOT NULL CONSTRAINT DF_phieu_kho_created DEFAULT SYSUTCDATETIME(),
 nguoi_ghi_so bigint NULL,
 thoi_diem_ghi_so datetime2 NULL,
 phien_ban bigint NOT NULL CONSTRAINT DF_phieu_kho_version DEFAULT 0,
 da_huy bit NOT NULL CONSTRAINT DF_phieu_kho_cancelled DEFAULT 0,
 nguoi_huy bigint NULL,
 thoi_diem_huy datetime2 NULL,
 che_do_phan_bo varchar(6) NULL,
 ly_do_chon_thu_cong nvarchar(500) NULL,
 ma_bam_khoa binary(32) NULL,
 ma_bam_noi_dung binary(32) NULL,
 thoi_diem_gan_khoa datetime2 NULL,
 CONSTRAINT UQ_phieu_kho_kind UNIQUE(phieu_id,loai_phieu),
 CONSTRAINT FK_phieu_kho_warehouse FOREIGN KEY(kho_id) REFERENCES dbo.kho(kho_id),
 CONSTRAINT FK_phieu_kho_partner FOREIGN KEY(doi_tac_id,loai_doi_tac) REFERENCES dbo.doi_tac(doi_tac_id,loai_doi_tac),
 CONSTRAINT FK_phieu_kho_creator FOREIGN KEY(nguoi_tao) REFERENCES dbo.nguoi_dung(nguoi_dung_id),
 CONSTRAINT FK_phieu_kho_poster FOREIGN KEY(nguoi_ghi_so) REFERENCES dbo.nguoi_dung(nguoi_dung_id),
 CONSTRAINT FK_phieu_kho_canceller FOREIGN KEY(nguoi_huy) REFERENCES dbo.nguoi_dung(nguoi_dung_id),
 CONSTRAINT CK_phieu_kho_kind CHECK((loai_phieu='NHAP' AND doi_tac_id IS NOT NULL AND loai_doi_tac IS NOT NULL AND loai_doi_tac='NCC' AND che_do_phan_bo IS NULL AND ly_do_chon_thu_cong IS NULL)
  OR (loai_phieu='XUAT' AND doi_tac_id IS NOT NULL AND loai_doi_tac IS NOT NULL AND loai_doi_tac='KH' AND che_do_phan_bo IS NOT NULL AND che_do_phan_bo IN('AUTO','MANUAL'))
  OR (loai_phieu='KIEM_KE' AND doi_tac_id IS NULL AND loai_doi_tac IS NULL AND che_do_phan_bo IS NULL AND ly_do_chon_thu_cong IS NULL)),
 CONSTRAINT CK_phieu_kho_status CHECK((trang_thai='DRAFT' AND nguoi_ghi_so IS NULL AND thoi_diem_ghi_so IS NULL)
  OR (trang_thai='POSTED' AND nguoi_ghi_so IS NOT NULL AND thoi_diem_ghi_so IS NOT NULL AND da_huy=0)),
 CONSTRAINT CK_phieu_kho_cancel CHECK((da_huy=0 AND nguoi_huy IS NULL AND thoi_diem_huy IS NULL)
  OR (da_huy=1 AND trang_thai='DRAFT' AND nguoi_huy IS NOT NULL AND thoi_diem_huy IS NOT NULL)),
 CONSTRAINT CK_phieu_kho_manual CHECK(che_do_phan_bo IS NULL OR che_do_phan_bo<>'MANUAL' OR (ly_do_chon_thu_cong IS NOT NULL AND LEN(LTRIM(RTRIM(ly_do_chon_thu_cong)))>0)),
 CONSTRAINT CK_phieu_kho_version CHECK(phien_ban>=0),
 CONSTRAINT CK_phieu_kho_creation_key CHECK((ma_bam_khoa IS NULL AND ma_bam_noi_dung IS NULL AND thoi_diem_gan_khoa IS NULL) OR (ma_bam_khoa IS NOT NULL AND ma_bam_noi_dung IS NOT NULL AND thoi_diem_gan_khoa IS NOT NULL))
);
CREATE UNIQUE INDEX UX_phieu_kho_creation_key ON dbo.phieu_kho(nguoi_tao,loai_phieu,ma_bam_khoa) WHERE ma_bam_khoa IS NOT NULL;
CREATE INDEX IX_phieu_kho_warehouse_type ON dbo.phieu_kho(kho_id,loai_phieu,phieu_id DESC);
CREATE TABLE dbo.chi_tiet_phieu_kho(
 chi_tiet_id bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_chi_tiet_phieu_kho PRIMARY KEY,
 phieu_id bigint NOT NULL,
 loai_phieu varchar(8) NOT NULL,
 san_pham_id bigint NULL,
 lo_hang_id bigint NULL,
 vi_tri_id bigint NULL,
 so_luong decimal(19,3) NULL,
 don_gia_nhap decimal(19,2) NULL,
 so_luong_so_sach decimal(19,3) NULL,
 so_luong_thuc_te decimal(19,3) NULL,
 phien_ban_ton_khi_chup bigint NULL,
 ma_ly_do varchar(16) NULL,
 ly_do nvarchar(500) NULL,
 CONSTRAINT UQ_chi_tiet_phieu_kho_kind UNIQUE(chi_tiet_id,loai_phieu),
 CONSTRAINT FK_chi_tiet_phieu_kho_header FOREIGN KEY(phieu_id,loai_phieu) REFERENCES dbo.phieu_kho(phieu_id,loai_phieu),
 CONSTRAINT FK_chi_tiet_phieu_kho_product FOREIGN KEY(san_pham_id) REFERENCES dbo.san_pham(san_pham_id),
 CONSTRAINT FK_chi_tiet_phieu_kho_lot FOREIGN KEY(lo_hang_id) REFERENCES dbo.lo_hang(lo_hang_id),
 CONSTRAINT FK_chi_tiet_phieu_kho_location FOREIGN KEY(vi_tri_id) REFERENCES dbo.vi_tri_kho(vi_tri_id),
 CONSTRAINT CK_chi_tiet_phieu_kho_shape CHECK(
  (loai_phieu='NHAP' AND san_pham_id IS NULL AND lo_hang_id IS NOT NULL AND vi_tri_id IS NOT NULL AND so_luong IS NOT NULL AND so_luong>0 AND don_gia_nhap IS NOT NULL AND don_gia_nhap>=0
   AND so_luong_so_sach IS NULL AND so_luong_thuc_te IS NULL AND phien_ban_ton_khi_chup IS NULL AND ma_ly_do IS NULL AND ly_do IS NULL)
  OR (loai_phieu='XUAT' AND san_pham_id IS NOT NULL AND lo_hang_id IS NULL AND vi_tri_id IS NULL AND so_luong IS NOT NULL AND so_luong>0 AND don_gia_nhap IS NULL
   AND so_luong_so_sach IS NULL AND so_luong_thuc_te IS NULL AND phien_ban_ton_khi_chup IS NULL AND ma_ly_do IS NULL AND ly_do IS NULL)
  OR (loai_phieu='KIEM_KE' AND san_pham_id IS NULL AND lo_hang_id IS NOT NULL AND vi_tri_id IS NOT NULL AND so_luong IS NULL AND don_gia_nhap IS NULL
   AND so_luong_so_sach IS NOT NULL AND so_luong_so_sach>=0 AND phien_ban_ton_khi_chup IS NOT NULL AND phien_ban_ton_khi_chup>=0)),
 CONSTRAINT CK_chi_tiet_phieu_kho_actual CHECK(so_luong_thuc_te IS NULL OR so_luong_thuc_te>=0),
 CONSTRAINT CK_chi_tiet_phieu_kho_reason CHECK(ma_ly_do IS NULL OR ma_ly_do IN('NATURAL_LOSS','DAMAGED','EXPIRED','COUNT_ERROR','OTHER')),
 CONSTRAINT CK_chi_tiet_phieu_kho_variance CHECK(so_luong_thuc_te IS NULL OR so_luong_so_sach=so_luong_thuc_te OR ma_ly_do IS NOT NULL),
 CONSTRAINT CK_chi_tiet_phieu_kho_increase CHECK(so_luong_thuc_te IS NULL OR so_luong_thuc_te<=so_luong_so_sach OR ma_ly_do IN('COUNT_ERROR','OTHER')),
 CONSTRAINT CK_chi_tiet_phieu_kho_other CHECK(ma_ly_do IS NULL OR ma_ly_do<>'OTHER' OR (ly_do IS NOT NULL AND LEN(LTRIM(RTRIM(ly_do)))>0))
);
CREATE UNIQUE INDEX UX_chi_tiet_phieu_kho_received_lot ON dbo.chi_tiet_phieu_kho(lo_hang_id) WHERE loai_phieu='NHAP';
CREATE UNIQUE INDEX UX_chi_tiet_phieu_kho_issue_product ON dbo.chi_tiet_phieu_kho(phieu_id,san_pham_id) WHERE loai_phieu='XUAT';
CREATE UNIQUE INDEX UX_chi_tiet_phieu_kho_count_balance ON dbo.chi_tiet_phieu_kho(phieu_id,lo_hang_id,vi_tri_id) WHERE loai_phieu='KIEM_KE';
CREATE INDEX IX_chi_tiet_phieu_kho_header ON dbo.chi_tiet_phieu_kho(phieu_id,chi_tiet_id);
CREATE TABLE dbo.nhat_ky_kho(
 nhat_ky_id bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_nhat_ky_kho PRIMARY KEY,
 loai_ban_ghi varchar(12) NOT NULL,
 chi_tiet_id bigint NULL,
 loai_phieu varchar(8) NULL,
 lo_hang_id bigint NOT NULL,
 vi_tri_id bigint NULL,
 kho_id bigint NOT NULL,
 chenh_lech_so_luong decimal(19,3) NULL,
 phien_ban_ton_da_xem bigint NULL,
 da_ghi_so bit NOT NULL,
 trang_thai_truoc varchar(16) NULL,
 trang_thai_chat_luong varchar(16) NULL,
 ly_do nvarchar(500) NULL,
 nguoi_tao bigint NOT NULL,
 thoi_diem_phat_sinh datetime2 NOT NULL CONSTRAINT DF_nhat_ky_kho_time DEFAULT SYSUTCDATETIME(),
 CONSTRAINT FK_nhat_ky_kho_line FOREIGN KEY(chi_tiet_id,loai_phieu) REFERENCES dbo.chi_tiet_phieu_kho(chi_tiet_id,loai_phieu),
 CONSTRAINT FK_nhat_ky_kho_lot FOREIGN KEY(lo_hang_id) REFERENCES dbo.lo_hang(lo_hang_id),
 CONSTRAINT FK_nhat_ky_kho_balance FOREIGN KEY(lo_hang_id,vi_tri_id) REFERENCES dbo.ton_kho(lo_hang_id,vi_tri_id),
 CONSTRAINT FK_nhat_ky_kho_warehouse FOREIGN KEY(kho_id) REFERENCES dbo.kho(kho_id),
 CONSTRAINT FK_nhat_ky_kho_creator FOREIGN KEY(nguoi_tao) REFERENCES dbo.nguoi_dung(nguoi_dung_id),
 CONSTRAINT CK_nhat_ky_kho_shape CHECK(
  (loai_ban_ghi IN('NHAP','XUAT','KIEM_KE') AND loai_phieu IS NOT NULL AND loai_phieu=loai_ban_ghi AND chi_tiet_id IS NOT NULL AND vi_tri_id IS NOT NULL
   AND chenh_lech_so_luong IS NOT NULL AND chenh_lech_so_luong<>0 AND trang_thai_truoc IS NULL AND trang_thai_chat_luong IS NULL AND ly_do IS NULL)
  OR (loai_ban_ghi='CHAT_LUONG' AND chi_tiet_id IS NULL AND loai_phieu IS NULL AND vi_tri_id IS NULL AND chenh_lech_so_luong IS NULL
   AND phien_ban_ton_da_xem IS NULL AND da_ghi_so=1 AND trang_thai_truoc IS NOT NULL AND trang_thai_truoc IN('AVAILABLE','QUARANTINED','DAMAGED')
   AND trang_thai_chat_luong IS NOT NULL AND trang_thai_chat_luong IN('AVAILABLE','QUARANTINED','DAMAGED') AND ly_do IS NOT NULL AND LEN(LTRIM(RTRIM(ly_do)))>0)),
 CONSTRAINT CK_nhat_ky_kho_sign CHECK((loai_ban_ghi<>'NHAP' OR chenh_lech_so_luong>0) AND (loai_ban_ghi<>'XUAT' OR chenh_lech_so_luong<0)),
 CONSTRAINT CK_nhat_ky_kho_posted CHECK(loai_ban_ghi='XUAT' OR da_ghi_so=1),
 CONSTRAINT CK_nhat_ky_kho_observed CHECK((loai_ban_ghi='XUAT' AND phien_ban_ton_da_xem IS NOT NULL AND phien_ban_ton_da_xem>=0) OR (loai_ban_ghi<>'XUAT' AND phien_ban_ton_da_xem IS NULL))
);
CREATE UNIQUE INDEX UX_nhat_ky_kho_allocation ON dbo.nhat_ky_kho(chi_tiet_id,lo_hang_id,vi_tri_id) WHERE loai_ban_ghi='XUAT';
CREATE UNIQUE INDEX UX_nhat_ky_kho_receipt ON dbo.nhat_ky_kho(chi_tiet_id) WHERE loai_ban_ghi='NHAP';
CREATE UNIQUE INDEX UX_nhat_ky_kho_count ON dbo.nhat_ky_kho(chi_tiet_id) WHERE loai_ban_ghi='KIEM_KE';
CREATE INDEX IX_nhat_ky_kho_period ON dbo.nhat_ky_kho(kho_id,da_ghi_so,thoi_diem_phat_sinh);
GO

DECLARE @partnerBase bigint=(SELECT MAX(n) FROM (VALUES(ISNULL((SELECT MAX(nha_cung_cap_id) FROM dbo.nha_cung_cap),0)),(ISNULL((SELECT MAX(khach_hang_id) FROM dbo.khach_hang),0))) v(n)),
 @receiptOffset bigint=(SELECT MAX(n) FROM (VALUES(ISNULL((SELECT MAX(phieu_nhap_id) FROM dbo.phieu_nhap),0)),(ISNULL((SELECT MAX(phieu_xuat_id) FROM dbo.phieu_xuat),0)),(ISNULL((SELECT MAX(phieu_kiem_ke_id) FROM dbo.phieu_kiem_ke),0))) v(n)),
 @receiptLineOffset bigint=(SELECT MAX(n) FROM (VALUES(ISNULL((SELECT MAX(chi_tiet_nhap_id) FROM dbo.chi_tiet_phieu_nhap),0)),(ISNULL((SELECT MAX(chi_tiet_xuat_id) FROM dbo.chi_tiet_phieu_xuat),0)),(ISNULL((SELECT MAX(chi_tiet_kiem_ke_id) FROM dbo.chi_tiet_kiem_ke),0))) v(n)),
 @supplierOffset bigint,
 @issueOffset bigint,
 @countOffset bigint,
 @issueLineOffset bigint,
 @countLineOffset bigint,
 @allocationOffset bigint=ISNULL((SELECT MAX(bien_dong_id) FROM dbo.bien_dong_ton_kho),0),
 @qualityOffset bigint;
-- New IDs sit above every old ID of the merged entity family. A stale URL or
-- form therefore cannot accidentally address a different migrated record.
SET @supplierOffset=@partnerBase+ISNULL((SELECT MAX(nha_cung_cap_id) FROM dbo.nha_cung_cap),0);
SET @issueOffset=@receiptOffset+ISNULL((SELECT MAX(phieu_nhap_id) FROM dbo.phieu_nhap),0);
SET @countOffset=@issueOffset+ISNULL((SELECT MAX(phieu_xuat_id) FROM dbo.phieu_xuat),0);
SET @issueLineOffset=@receiptLineOffset+ISNULL((SELECT MAX(chi_tiet_nhap_id) FROM dbo.chi_tiet_phieu_nhap),0);
SET @countLineOffset=@issueLineOffset+ISNULL((SELECT MAX(chi_tiet_xuat_id) FROM dbo.chi_tiet_phieu_xuat),0);
SET @qualityOffset=@allocationOffset+ISNULL((SELECT MAX(phan_bo_xuat_id) FROM dbo.phan_bo_xuat_kho),0);
SET IDENTITY_INSERT dbo.doi_tac ON;
INSERT dbo.doi_tac(doi_tac_id,loai_doi_tac,ma_doi_tac,ten_doi_tac,so_dien_thoai,dia_chi,dang_hoat_dong,phien_ban,co_anh,phien_ban_anh,du_lieu_anh)
 SELECT nha_cung_cap_id+@partnerBase,'NCC',ma_nha_cung_cap,ten_nha_cung_cap,so_dien_thoai,dia_chi,dang_hoat_dong,phien_ban,co_anh,phien_ban_anh,du_lieu_anh FROM dbo.nha_cung_cap;
INSERT dbo.doi_tac(doi_tac_id,loai_doi_tac,ma_doi_tac,ten_doi_tac,so_dien_thoai,dia_chi,dang_hoat_dong,phien_ban)
 SELECT khach_hang_id+@supplierOffset,'KH',ma_khach_hang,ten_khach_hang,so_dien_thoai,dia_chi,dang_hoat_dong,phien_ban FROM dbo.khach_hang;
SET IDENTITY_INSERT dbo.doi_tac OFF;
SET IDENTITY_INSERT dbo.phieu_kho ON;
INSERT dbo.phieu_kho(phieu_id,loai_phieu,ma_phieu,kho_id,doi_tac_id,loai_doi_tac,trang_thai,ghi_chu,nguoi_tao,thoi_diem_tao,nguoi_ghi_so,thoi_diem_ghi_so,phien_ban,da_huy,nguoi_huy,thoi_diem_huy)
 SELECT phieu_nhap_id+@receiptOffset,'NHAP',ma_phieu_nhap,kho_id,nha_cung_cap_id+@partnerBase,'NCC',trang_thai,ghi_chu,nguoi_tao,thoi_diem_tao,nguoi_ghi_so,thoi_diem_ghi_so,phien_ban,da_huy,nguoi_huy,thoi_diem_huy FROM dbo.phieu_nhap;
INSERT dbo.phieu_kho(phieu_id,loai_phieu,ma_phieu,kho_id,doi_tac_id,loai_doi_tac,trang_thai,ghi_chu,nguoi_tao,thoi_diem_tao,nguoi_ghi_so,thoi_diem_ghi_so,phien_ban,da_huy,nguoi_huy,thoi_diem_huy,che_do_phan_bo,ly_do_chon_thu_cong)
 SELECT phieu_xuat_id+@issueOffset,'XUAT',ma_phieu_xuat,kho_id,khach_hang_id+@supplierOffset,'KH',trang_thai,ghi_chu,nguoi_tao,thoi_diem_tao,nguoi_ghi_so,thoi_diem_ghi_so,phien_ban,da_huy,nguoi_huy,thoi_diem_huy,che_do_phan_bo,ly_do_chon_thu_cong FROM dbo.phieu_xuat;
INSERT dbo.phieu_kho(phieu_id,loai_phieu,ma_phieu,kho_id,trang_thai,ghi_chu,nguoi_tao,thoi_diem_tao,nguoi_ghi_so,thoi_diem_ghi_so,phien_ban,da_huy,nguoi_huy,thoi_diem_huy)
 SELECT phieu_kiem_ke_id+@countOffset,'KIEM_KE',ma_phieu_kiem_ke,kho_id,trang_thai,ghi_chu,nguoi_tao,thoi_diem_tao,nguoi_ghi_so,thoi_diem_ghi_so,phien_ban,da_huy,nguoi_huy,thoi_diem_huy FROM dbo.phieu_kiem_ke;
SET IDENTITY_INSERT dbo.phieu_kho OFF;
IF EXISTS(SELECT COALESCE(phieu_nhap_id,phieu_xuat_id,phieu_kiem_ke_id) id,loai_thao_tac FROM dbo.khoa_tao_chung_tu GROUP BY COALESCE(phieu_nhap_id,phieu_xuat_id,phieu_kiem_ke_id),loai_thao_tac HAVING COUNT(*)>1)
 THROW 51072,'Mot phieu co nhieu khoa tao; can doi chieu truoc khi gop.',1;
UPDATE p SET ma_bam_khoa=k.ma_bam_khoa,ma_bam_noi_dung=k.ma_bam_noi_dung,thoi_diem_gan_khoa=k.thoi_diem_tao
 FROM dbo.phieu_kho p JOIN dbo.khoa_tao_chung_tu k ON p.nguoi_tao=k.nguoi_dung_id AND
  ((p.loai_phieu='NHAP' AND k.loai_thao_tac='RECEIPT' AND p.phieu_id=k.phieu_nhap_id+@receiptOffset)
   OR (p.loai_phieu='XUAT' AND k.loai_thao_tac='ISSUE' AND p.phieu_id=k.phieu_xuat_id+@issueOffset)
   OR (p.loai_phieu='KIEM_KE' AND k.loai_thao_tac='COUNT' AND p.phieu_id=k.phieu_kiem_ke_id+@countOffset));
IF @@ROWCOUNT<>(SELECT COUNT_BIG(*) FROM dbo.khoa_tao_chung_tu)
 THROW 51073,'Khong chuyen du khoa chong tao trung.',1;
SET IDENTITY_INSERT dbo.chi_tiet_phieu_kho ON;
INSERT dbo.chi_tiet_phieu_kho(chi_tiet_id,phieu_id,loai_phieu,lo_hang_id,vi_tri_id,so_luong,don_gia_nhap)
 SELECT chi_tiet_nhap_id+@receiptLineOffset,phieu_nhap_id+@receiptOffset,'NHAP',lo_hang_id,vi_tri_id,so_luong,don_gia_nhap FROM dbo.chi_tiet_phieu_nhap;
INSERT dbo.chi_tiet_phieu_kho(chi_tiet_id,phieu_id,loai_phieu,san_pham_id,so_luong)
 SELECT chi_tiet_xuat_id+@issueLineOffset,phieu_xuat_id+@issueOffset,'XUAT',san_pham_id,so_luong_yeu_cau FROM dbo.chi_tiet_phieu_xuat;
INSERT dbo.chi_tiet_phieu_kho(chi_tiet_id,phieu_id,loai_phieu,lo_hang_id,vi_tri_id,so_luong_so_sach,so_luong_thuc_te,phien_ban_ton_khi_chup,ma_ly_do,ly_do)
 SELECT chi_tiet_kiem_ke_id+@countLineOffset,phieu_kiem_ke_id+@countOffset,'KIEM_KE',lo_hang_id,vi_tri_id,so_luong_so_sach,so_luong_thuc_te,phien_ban_ton_khi_chup,ma_ly_do,ly_do FROM dbo.chi_tiet_kiem_ke;
SET IDENTITY_INSERT dbo.chi_tiet_phieu_kho OFF;
SET IDENTITY_INSERT dbo.nhat_ky_kho ON;
INSERT dbo.nhat_ky_kho(nhat_ky_id,loai_ban_ghi,chi_tiet_id,loai_phieu,lo_hang_id,vi_tri_id,kho_id,chenh_lech_so_luong,phien_ban_ton_da_xem,da_ghi_so,nguoi_tao,thoi_diem_phat_sinh)
 SELECT m.bien_dong_id,CASE WHEN m.chi_tiet_nhap_id IS NOT NULL THEN 'NHAP' WHEN m.phan_bo_xuat_id IS NOT NULL THEN 'XUAT' ELSE 'KIEM_KE' END,
  CASE WHEN m.chi_tiet_nhap_id IS NOT NULL THEN m.chi_tiet_nhap_id+@receiptLineOffset WHEN m.phan_bo_xuat_id IS NOT NULL THEN a.chi_tiet_xuat_id+@issueLineOffset ELSE m.chi_tiet_kiem_ke_id+@countLineOffset END,
  CASE WHEN m.chi_tiet_nhap_id IS NOT NULL THEN 'NHAP' WHEN m.phan_bo_xuat_id IS NOT NULL THEN 'XUAT' ELSE 'KIEM_KE' END,
  m.lo_hang_id,m.vi_tri_id,s.kho_id,m.chenh_lech_so_luong,a.phien_ban_ton_da_xem,1,m.nguoi_tao,m.thoi_diem_phat_sinh
 FROM dbo.bien_dong_ton_kho m JOIN dbo.vi_tri_kho s ON s.vi_tri_id=m.vi_tri_id LEFT JOIN dbo.phan_bo_xuat_kho a ON a.phan_bo_xuat_id=m.phan_bo_xuat_id;
INSERT dbo.nhat_ky_kho(nhat_ky_id,loai_ban_ghi,chi_tiet_id,loai_phieu,lo_hang_id,vi_tri_id,kho_id,chenh_lech_so_luong,phien_ban_ton_da_xem,da_ghi_so,nguoi_tao,thoi_diem_phat_sinh)
 SELECT a.phan_bo_xuat_id+@allocationOffset,'XUAT',a.chi_tiet_xuat_id+@issueLineOffset,'XUAT',a.lo_hang_id,a.vi_tri_id,s.kho_id,-a.so_luong,a.phien_ban_ton_da_xem,0,p.nguoi_tao,p.thoi_diem_tao
 FROM dbo.phan_bo_xuat_kho a JOIN dbo.chi_tiet_phieu_xuat l ON l.chi_tiet_xuat_id=a.chi_tiet_xuat_id JOIN dbo.phieu_xuat p ON p.phieu_xuat_id=l.phieu_xuat_id JOIN dbo.vi_tri_kho s ON s.vi_tri_id=a.vi_tri_id
 WHERE NOT EXISTS(SELECT 1 FROM dbo.bien_dong_ton_kho m WHERE m.phan_bo_xuat_id=a.phan_bo_xuat_id);
INSERT dbo.nhat_ky_kho(nhat_ky_id,loai_ban_ghi,lo_hang_id,kho_id,da_ghi_so,trang_thai_truoc,trang_thai_chat_luong,ly_do,nguoi_tao,thoi_diem_phat_sinh)
 SELECT thay_doi_id+@qualityOffset,'CHAT_LUONG',lo_hang_id,kho_id,1,trang_thai_truoc,trang_thai_chat_luong,ly_do,nguoi_thay_doi,thoi_diem_thay_doi FROM dbo.lich_su_chat_luong_lo;
SET IDENTITY_INSERT dbo.nhat_ky_kho OFF;
IF EXISTS(SELECT 1 FROM dbo.doi_tac WHERE doi_tac_id<=@partnerBase)
 OR EXISTS(SELECT 1 FROM dbo.phieu_kho WHERE phieu_id<=@receiptOffset)
 OR EXISTS(SELECT 1 FROM dbo.chi_tiet_phieu_kho WHERE chi_tiet_id<=@receiptLineOffset)
 THROW 51079,'Vung ID moi trung voi ID cu; dung nang cap de tranh tro nham ban ghi.',1;
IF (SELECT COUNT_BIG(*) FROM dbo.phieu_kho)<>(SELECT COUNT_BIG(*) FROM dbo.phieu_nhap)+(SELECT COUNT_BIG(*) FROM dbo.phieu_xuat)+(SELECT COUNT_BIG(*) FROM dbo.phieu_kiem_ke)
 OR (SELECT COUNT_BIG(*) FROM dbo.chi_tiet_phieu_kho)<>(SELECT COUNT_BIG(*) FROM dbo.chi_tiet_phieu_nhap)+(SELECT COUNT_BIG(*) FROM dbo.chi_tiet_phieu_xuat)+(SELECT COUNT_BIG(*) FROM dbo.chi_tiet_kiem_ke)
 OR (SELECT COUNT_BIG(*) FROM dbo.nhat_ky_kho WHERE da_ghi_so=1 AND loai_ban_ghi<>'CHAT_LUONG')<>(SELECT COUNT_BIG(*) FROM dbo.bien_dong_ton_kho)
 OR (SELECT COUNT_BIG(*) FROM dbo.nhat_ky_kho WHERE loai_ban_ghi='XUAT')<>(SELECT COUNT_BIG(*) FROM dbo.phan_bo_xuat_kho)
 OR (SELECT COUNT_BIG(*) FROM dbo.nhat_ky_kho WHERE loai_ban_ghi='CHAT_LUONG')<>(SELECT COUNT_BIG(*) FROM dbo.lich_su_chat_luong_lo)
 OR (SELECT COUNT_BIG(*) FROM dbo.doi_tac)<>(SELECT COUNT_BIG(*) FROM dbo.nha_cung_cap)+(SELECT COUNT_BIG(*) FROM dbo.khach_hang)
 THROW 51074,'Khong chuyen du ban ghi nghiep vu.',1;
IF EXISTS(SELECT 1 FROM dbo.nha_cung_cap s JOIN dbo.doi_tac p ON p.doi_tac_id=s.nha_cung_cap_id+@partnerBase AND p.loai_doi_tac='NCC'
 WHERE ISNULL(DATALENGTH(s.du_lieu_anh),-1)<>ISNULL(DATALENGTH(p.du_lieu_anh),-1) OR HASHBYTES('SHA2_256',s.du_lieu_anh)<>HASHBYTES('SHA2_256',p.du_lieu_anh))
 THROW 51075,'Anh nha cung cap khong khop.',1;
-- Retain all user-role assignments; fixed role definitions are code + CHECK.
ALTER TABLE dbo.nguoi_dung_vai_tro ADD CONSTRAINT CK_nguoi_dung_vai_tro_codes CHECK(ma_vai_tro IN('ROLE_ADMIN','ROLE_WAREHOUSE_MANAGER','ROLE_STAFF'));
DECLARE @retired TABLE(name sysname PRIMARY KEY);
INSERT @retired VALUES(N'nha_cung_cap'),(N'khach_hang'),(N'phieu_nhap'),(N'phieu_xuat'),(N'phieu_kiem_ke'),
 (N'chi_tiet_phieu_nhap'),(N'chi_tiet_phieu_xuat'),(N'chi_tiet_kiem_ke'),(N'phan_bo_xuat_kho'),
 (N'bien_dong_ton_kho'),(N'lich_su_chat_luong_lo'),(N'khoa_tao_chung_tu'),(N'vai_tro');
IF (SELECT COUNT(*) FROM sys.tables WHERE schema_id=SCHEMA_ID('dbo') AND name IN(SELECT name FROM @retired))<>13
 THROW 51076,'Thieu bang nguon de doi chieu V16.',1;
DECLARE @drop nvarchar(max)=N'';
SELECT @drop+=N'ALTER TABLE dbo.'+QUOTENAME(t.name)+N' DROP CONSTRAINT '+QUOTENAME(f.name)+N';'
 FROM sys.foreign_keys f JOIN sys.tables t ON t.object_id=f.parent_object_id
 WHERE f.parent_object_id IN(SELECT object_id FROM sys.tables WHERE schema_id=SCHEMA_ID('dbo') AND name IN(SELECT name FROM @retired))
 OR f.referenced_object_id IN(SELECT object_id FROM sys.tables WHERE schema_id=SCHEMA_ID('dbo') AND name IN(SELECT name FROM @retired));
EXEC sys.sp_executesql @drop;
DROP TABLE dbo.nha_cung_cap,dbo.khach_hang,dbo.phieu_nhap,dbo.phieu_xuat,dbo.phieu_kiem_ke,
 dbo.chi_tiet_phieu_nhap,dbo.chi_tiet_phieu_xuat,dbo.chi_tiet_kiem_ke,dbo.phan_bo_xuat_kho,
 dbo.bien_dong_ton_kho,dbo.lich_su_chat_luong_lo,dbo.khoa_tao_chung_tu,dbo.vai_tro;

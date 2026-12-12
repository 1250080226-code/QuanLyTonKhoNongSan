-- V17: Xuất kho theo yêu cầu khách hàng và kiểm tra chất lượng 3 điểm (nhập / định kỳ / xuất).
-- Chỉ THÊM bảng/cột mới; không sửa hay xóa dữ liệu V1–V16. Chạy qua Flyway có transaction.
SET XACT_ABORT ON;
IF OBJECT_ID(N'dbo.phieu_kho') IS NULL OR OBJECT_ID(N'dbo.yeu_cau_xuat') IS NOT NULL
 THROW 51171,'Schema khong phu hop cho V17.',1;

-- Phân hạng và lần kiểm tra gần nhất của lô. NULL = chưa phân hạng / chưa kiểm tra (dữ liệu cũ).
ALTER TABLE dbo.lo_hang ADD
 hang_chat_luong varchar(6) NULL CONSTRAINT CK_lo_hang_grade CHECK(hang_chat_luong IS NULL OR hang_chat_luong IN('LOAI_1','LOAI_2')),
 thoi_diem_kiem_tra_gan_nhat datetime2 NULL;

-- Chu kỳ kiểm tra định kỳ theo nhóm hàng (rau quả 1 ngày, hạt khô 7 ngày...). Mặc định 7 ngày.
ALTER TABLE dbo.nhom_hang ADD
 chu_ky_kiem_tra_ngay int NOT NULL CONSTRAINT DF_nhom_hang_check_interval DEFAULT 7
  CONSTRAINT CK_nhom_hang_check_interval CHECK(chu_ky_kiem_tra_ngay BETWEEN 1 AND 365);

-- Đơn yêu cầu xuất của khách hàng (khách không đăng nhập; người trong kho nhập thay).
CREATE TABLE dbo.yeu_cau_xuat(
 yeu_cau_id bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_yeu_cau_xuat PRIMARY KEY,
 ma_yeu_cau nvarchar(40) NOT NULL CONSTRAINT UQ_yeu_cau_xuat_code UNIQUE,
 kho_id bigint NOT NULL,
 doi_tac_id bigint NOT NULL,
 loai_doi_tac varchar(3) NOT NULL CONSTRAINT DF_yeu_cau_xuat_partner_kind DEFAULT 'KH',
 ngay_muon_nhan date NOT NULL,
 dia_chi_giao nvarchar(300) NULL,
 ghi_chu nvarchar(1000) NULL,
 trang_thai varchar(10) NOT NULL CONSTRAINT DF_yeu_cau_xuat_status DEFAULT 'CHO_DUYET',
 nguoi_tao bigint NOT NULL,
 thoi_diem_tao datetime2 NOT NULL CONSTRAINT DF_yeu_cau_xuat_created DEFAULT SYSUTCDATETIME(),
 nguoi_duyet bigint NULL,
 thoi_diem_duyet datetime2 NULL,
 ghi_chu_duyet nvarchar(500) NULL,
 ly_do_tu_choi nvarchar(500) NULL,
 nguoi_dong bigint NULL,
 thoi_diem_dong datetime2 NULL,
 ly_do_huy nvarchar(500) NULL,
 phien_ban bigint NOT NULL CONSTRAINT DF_yeu_cau_xuat_version DEFAULT 0,
 CONSTRAINT FK_yeu_cau_xuat_warehouse FOREIGN KEY(kho_id) REFERENCES dbo.kho(kho_id),
 CONSTRAINT FK_yeu_cau_xuat_customer FOREIGN KEY(doi_tac_id,loai_doi_tac) REFERENCES dbo.doi_tac(doi_tac_id,loai_doi_tac),
 CONSTRAINT FK_yeu_cau_xuat_creator FOREIGN KEY(nguoi_tao) REFERENCES dbo.nguoi_dung(nguoi_dung_id),
 CONSTRAINT FK_yeu_cau_xuat_approver FOREIGN KEY(nguoi_duyet) REFERENCES dbo.nguoi_dung(nguoi_dung_id),
 CONSTRAINT FK_yeu_cau_xuat_closer FOREIGN KEY(nguoi_dong) REFERENCES dbo.nguoi_dung(nguoi_dung_id),
 CONSTRAINT CK_yeu_cau_xuat_customer CHECK(loai_doi_tac='KH'),
 CONSTRAINT CK_yeu_cau_xuat_status CHECK(trang_thai IN('CHO_DUYET','DA_DUYET','DANG_SOAN','DA_XUAT','HOAN_TAT','TU_CHOI','DA_HUY')),
 -- Người/thời điểm duyệt đi cùng nhau; đơn đã duyệt trở đi phải có người duyệt; đơn chờ/từ chối thì chưa có.
 -- Đơn hủy có thể hủy trước hoặc sau khi duyệt.
 CONSTRAINT CK_yeu_cau_xuat_approval_pair CHECK((nguoi_duyet IS NULL AND thoi_diem_duyet IS NULL) OR (nguoi_duyet IS NOT NULL AND thoi_diem_duyet IS NOT NULL)),
 CONSTRAINT CK_yeu_cau_xuat_approved CHECK(trang_thai NOT IN('DA_DUYET','DANG_SOAN','DA_XUAT','HOAN_TAT') OR nguoi_duyet IS NOT NULL),
 CONSTRAINT CK_yeu_cau_xuat_unapproved CHECK(trang_thai NOT IN('CHO_DUYET','TU_CHOI') OR nguoi_duyet IS NULL),
 CONSTRAINT CK_yeu_cau_xuat_reject CHECK((trang_thai='TU_CHOI' AND ly_do_tu_choi IS NOT NULL AND LEN(LTRIM(RTRIM(ly_do_tu_choi)))>0 AND nguoi_dong IS NOT NULL)
  OR (trang_thai<>'TU_CHOI' AND ly_do_tu_choi IS NULL)),
 CONSTRAINT CK_yeu_cau_xuat_cancel CHECK((trang_thai='DA_HUY' AND ly_do_huy IS NOT NULL AND LEN(LTRIM(RTRIM(ly_do_huy)))>0 AND nguoi_dong IS NOT NULL)
  OR (trang_thai<>'DA_HUY' AND ly_do_huy IS NULL)),
 CONSTRAINT CK_yeu_cau_xuat_closed CHECK((trang_thai IN('TU_CHOI','DA_HUY','HOAN_TAT') AND nguoi_dong IS NOT NULL AND thoi_diem_dong IS NOT NULL)
  OR (trang_thai NOT IN('TU_CHOI','DA_HUY','HOAN_TAT') AND nguoi_dong IS NULL AND thoi_diem_dong IS NULL)),
 CONSTRAINT CK_yeu_cau_xuat_version CHECK(phien_ban>=0)
);
CREATE INDEX IX_yeu_cau_xuat_warehouse_status ON dbo.yeu_cau_xuat(kho_id,trang_thai,yeu_cau_id DESC);

-- Dòng yêu cầu: số lượng và yêu cầu chất lượng riêng của khách.
CREATE TABLE dbo.chi_tiet_yeu_cau(
 chi_tiet_yeu_cau_id bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_chi_tiet_yeu_cau PRIMARY KEY,
 yeu_cau_id bigint NOT NULL,
 san_pham_id bigint NOT NULL,
 so_luong_yeu_cau decimal(19,3) NOT NULL,
 so_luong_duyet decimal(19,3) NULL,
 so_luong_thuc_xuat decimal(19,3) NULL,
 hang_yeu_cau varchar(6) NULL,
 han_dung_con_lai_toi_thieu int NULL,
 do_chin nvarchar(100) NULL,
 quy_cach_dong_goi nvarchar(200) NULL,
 yeu_cau_khac nvarchar(500) NULL,
 CONSTRAINT FK_chi_tiet_yeu_cau_request FOREIGN KEY(yeu_cau_id) REFERENCES dbo.yeu_cau_xuat(yeu_cau_id),
 CONSTRAINT FK_chi_tiet_yeu_cau_product FOREIGN KEY(san_pham_id) REFERENCES dbo.san_pham(san_pham_id),
 CONSTRAINT UQ_chi_tiet_yeu_cau_product UNIQUE(yeu_cau_id,san_pham_id),
 CONSTRAINT CK_chi_tiet_yeu_cau_quantity CHECK(so_luong_yeu_cau>0
  AND (so_luong_duyet IS NULL OR so_luong_duyet BETWEEN 0 AND so_luong_yeu_cau)
  AND (so_luong_thuc_xuat IS NULL OR so_luong_thuc_xuat>=0)),
 CONSTRAINT CK_chi_tiet_yeu_cau_grade CHECK(hang_yeu_cau IS NULL OR hang_yeu_cau IN('LOAI_1','LOAI_2')),
 CONSTRAINT CK_chi_tiet_yeu_cau_shelf_life CHECK(han_dung_con_lai_toi_thieu IS NULL OR han_dung_con_lai_toi_thieu BETWEEN 0 AND 3650)
);

-- Phiếu kiểm tra chất lượng của một lô tại một thời điểm.
CREATE TABLE dbo.phieu_kiem_tra_cl(
 phieu_kiem_tra_id bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_phieu_kiem_tra_cl PRIMARY KEY,
 ma_phieu_kiem_tra nvarchar(40) NOT NULL CONSTRAINT UQ_phieu_kiem_tra_cl_code UNIQUE,
 lo_hang_id bigint NOT NULL,
 kho_id bigint NOT NULL,
 loai_kiem_tra varchar(8) NOT NULL,
 yeu_cau_id bigint NULL,
 ket_qua varchar(9) NOT NULL,
 hang_ket_luan varchar(6) NULL,
 xu_ly_khong_dat varchar(8) NULL,
 ty_le_mau decimal(5,2) NULL,
 so_luong_can_lai decimal(19,3) NULL,
 nhiet_do decimal(4,1) NULL,
 do_am decimal(4,1) NULL,
 ghi_chu nvarchar(1000) NULL,
 nguoi_kiem_tra bigint NOT NULL,
 thoi_diem_kiem_tra datetime2 NOT NULL CONSTRAINT DF_phieu_kiem_tra_cl_time DEFAULT SYSUTCDATETIME(),
 CONSTRAINT FK_phieu_kiem_tra_cl_lot FOREIGN KEY(lo_hang_id) REFERENCES dbo.lo_hang(lo_hang_id),
 CONSTRAINT FK_phieu_kiem_tra_cl_warehouse FOREIGN KEY(kho_id) REFERENCES dbo.kho(kho_id),
 CONSTRAINT FK_phieu_kiem_tra_cl_request FOREIGN KEY(yeu_cau_id) REFERENCES dbo.yeu_cau_xuat(yeu_cau_id),
 CONSTRAINT FK_phieu_kiem_tra_cl_inspector FOREIGN KEY(nguoi_kiem_tra) REFERENCES dbo.nguoi_dung(nguoi_dung_id),
 CONSTRAINT CK_phieu_kiem_tra_cl_type CHECK((loai_kiem_tra='XUAT' AND yeu_cau_id IS NOT NULL)
  OR (loai_kiem_tra IN('NHAP','DINH_KY') AND yeu_cau_id IS NULL)),
 CONSTRAINT CK_phieu_kiem_tra_cl_result CHECK((ket_qua='DAT' AND xu_ly_khong_dat IS NULL)
  OR (ket_qua='KHONG_DAT' AND xu_ly_khong_dat IS NOT NULL AND xu_ly_khong_dat IN('HA_CAP','CACH_LY','HUY'))),
 CONSTRAINT CK_phieu_kiem_tra_cl_grade CHECK(hang_ket_luan IS NULL OR hang_ket_luan IN('LOAI_1','LOAI_2')),
 CONSTRAINT CK_phieu_kiem_tra_cl_measures CHECK((ty_le_mau IS NULL OR (ty_le_mau>0 AND ty_le_mau<=100))
  AND (so_luong_can_lai IS NULL OR so_luong_can_lai>=0)
  AND (do_am IS NULL OR do_am BETWEEN 0 AND 100))
);
CREATE INDEX IX_phieu_kiem_tra_cl_lot ON dbo.phieu_kiem_tra_cl(lo_hang_id,phieu_kiem_tra_id DESC);
CREATE INDEX IX_phieu_kiem_tra_cl_warehouse ON dbo.phieu_kiem_tra_cl(kho_id,thoi_diem_kiem_tra DESC);

-- Kết quả từng tiêu chí của phiếu kiểm tra.
CREATE TABLE dbo.chi_tiet_kiem_tra(
 chi_tiet_kiem_tra_id bigint IDENTITY(1,1) NOT NULL CONSTRAINT PK_chi_tiet_kiem_tra PRIMARY KEY,
 phieu_kiem_tra_id bigint NOT NULL,
 tieu_chi varchar(16) NOT NULL,
 gia_tri_do nvarchar(200) NULL,
 dat bit NOT NULL,
 CONSTRAINT FK_chi_tiet_kiem_tra_check FOREIGN KEY(phieu_kiem_tra_id) REFERENCES dbo.phieu_kiem_tra_cl(phieu_kiem_tra_id),
 CONSTRAINT UQ_chi_tiet_kiem_tra_criterion UNIQUE(phieu_kiem_tra_id,tieu_chi),
 CONSTRAINT CK_chi_tiet_kiem_tra_criterion CHECK(tieu_chi IN('MAU_SAC','DO_TUOI','MUI','DAP_NAT','NAM_MOC','SAU_MOT','HAN_SU_DUNG','HANG_QUY_CACH','KHOI_LUONG','BAO_BI_NHAN'))
);

-- Liên kết phiếu xuất với đơn yêu cầu (NULL = phiếu xuất trực tiếp kiểu cũ, giữ nguyên hành vi).
ALTER TABLE dbo.phieu_kho ADD yeu_cau_id bigint NULL
 CONSTRAINT FK_phieu_kho_request REFERENCES dbo.yeu_cau_xuat(yeu_cau_id);
GO
ALTER TABLE dbo.phieu_kho ADD CONSTRAINT CK_phieu_kho_request CHECK(yeu_cau_id IS NULL OR loai_phieu='XUAT');
CREATE UNIQUE INDEX UX_phieu_kho_active_request ON dbo.phieu_kho(yeu_cau_id) WHERE yeu_cau_id IS NOT NULL AND da_huy=0;

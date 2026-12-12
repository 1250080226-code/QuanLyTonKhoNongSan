-- V18: Xác nhận thanh toán cho đơn yêu cầu xuất (cách gọn, không khôi phục phân hệ công nợ/giá bán đã bỏ ở V15).
-- Chỉ THÊM cột vào yeu_cau_xuat; không đổi dữ liệu cũ. Đơn hiện có mặc định Chưa thanh toán.
SET XACT_ABORT ON;
IF OBJECT_ID(N'dbo.yeu_cau_xuat') IS NULL OR COL_LENGTH(N'dbo.yeu_cau_xuat',N'trang_thai_thanh_toan') IS NOT NULL
 THROW 51181,'Schema khong phu hop cho V18.',1;

ALTER TABLE dbo.yeu_cau_xuat ADD
 trang_thai_thanh_toan varchar(8) NOT NULL CONSTRAINT DF_yeu_cau_xuat_payment_status DEFAULT 'CHUA_TT'
  CONSTRAINT CK_yeu_cau_xuat_payment_status CHECK(trang_thai_thanh_toan IN('CHUA_TT','DA_TT')),
 so_tien_thanh_toan decimal(19,2) NULL,
 hinh_thuc_thanh_toan varchar(12) NULL
  CONSTRAINT CK_yeu_cau_xuat_payment_method CHECK(hinh_thuc_thanh_toan IS NULL OR hinh_thuc_thanh_toan IN('TIEN_MAT','CHUYEN_KHOAN','KHAC')),
 ghi_chu_thanh_toan nvarchar(300) NULL,
 nguoi_xac_nhan_thanh_toan bigint NULL CONSTRAINT FK_yeu_cau_xuat_payment_user REFERENCES dbo.nguoi_dung(nguoi_dung_id),
 thoi_diem_thanh_toan datetime2 NULL;
GO
-- Đã thanh toán thì phải đủ số tiền > 0, hình thức, người và thời điểm xác nhận; chưa thanh toán thì để trống.
ALTER TABLE dbo.yeu_cau_xuat ADD CONSTRAINT CK_yeu_cau_xuat_payment CHECK(
 (trang_thai_thanh_toan='DA_TT' AND so_tien_thanh_toan IS NOT NULL AND so_tien_thanh_toan>0 AND hinh_thuc_thanh_toan IS NOT NULL
   AND nguoi_xac_nhan_thanh_toan IS NOT NULL AND thoi_diem_thanh_toan IS NOT NULL)
 OR (trang_thai_thanh_toan='CHUA_TT' AND so_tien_thanh_toan IS NULL AND hinh_thuc_thanh_toan IS NULL AND ghi_chu_thanh_toan IS NULL
   AND nguoi_xac_nhan_thanh_toan IS NULL AND thoi_diem_thanh_toan IS NULL));
-- Chỉ đơn đã duyệt trở đi mới có thể đã thanh toán; đơn đã thanh toán không ở trạng thái Từ chối / Đã hủy.
ALTER TABLE dbo.yeu_cau_xuat ADD CONSTRAINT CK_yeu_cau_xuat_payment_state CHECK(
 trang_thai_thanh_toan='CHUA_TT' OR trang_thai IN('DA_DUYET','DANG_SOAN','DA_XUAT','HOAN_TAT'));

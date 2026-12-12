-- Xóa DỮ LIỆU GIAO DỊCH của kho DEMO01 để nạp lại bộ demo sạch (seed-demo.mjs).
-- GIỮ NGUYÊN: kho, vị trí, nông sản + ảnh, nhóm hàng, đơn vị, nhà cung cấp, khách hàng, tài khoản/quyền.
-- XÓA: phiếu nhập/xuất/kiểm kê, lô, tồn, nhật ký kho, đơn yêu cầu xuất, phiếu kiểm tra chất lượng của DEMO01.
-- BẮT BUỘC sao lưu database trước khi chạy. Chạy bằng sqlcmd -d NongSanInventoryDev -i reset-demo01.sql
-- sqlcmd mặc định QUOTED_IDENTIFIER OFF; chỉ mục có lọc (filtered index) yêu cầu bật các tùy chọn sau.
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
SET XACT_ABORT ON;
SET NOCOUNT ON;
IF DB_NAME() NOT LIKE N'NongSanInventory%' THROW 51201,'Sai database.',1;
DECLARE @kho bigint=(SELECT kho_id FROM dbo.kho WHERE ma_kho=N'DEMO01');
IF @kho IS NULL THROW 51202,'Khong tim thay kho DEMO01.',1;

BEGIN TRANSACTION;
DECLARE @lots TABLE(lo_hang_id bigint PRIMARY KEY);
INSERT @lots SELECT DISTINCT l.lo_hang_id FROM dbo.chi_tiet_phieu_kho l JOIN dbo.phieu_kho d ON d.phieu_id=l.phieu_id
 WHERE d.kho_id=@kho AND l.loai_phieu='NHAP' AND l.lo_hang_id IS NOT NULL;
-- Lô của kho DEMO01 không được dùng ở kho khác.
IF EXISTS(SELECT 1 FROM dbo.ton_kho b JOIN dbo.vi_tri_kho s ON s.vi_tri_id=b.vi_tri_id WHERE s.kho_id<>@kho AND b.lo_hang_id IN(SELECT lo_hang_id FROM @lots))
 THROW 51203,'Lo cua DEMO01 dang nam o kho khac, dung lai.',1;

DELETE c FROM dbo.chi_tiet_kiem_tra c JOIN dbo.phieu_kiem_tra_cl q ON q.phieu_kiem_tra_id=c.phieu_kiem_tra_id WHERE q.kho_id=@kho;
DELETE FROM dbo.phieu_kiem_tra_cl WHERE kho_id=@kho;
DELETE FROM dbo.nhat_ky_kho WHERE kho_id=@kho;
DELETE b FROM dbo.ton_kho b JOIN dbo.vi_tri_kho s ON s.vi_tri_id=b.vi_tri_id WHERE s.kho_id=@kho;
DELETE l FROM dbo.chi_tiet_phieu_kho l JOIN dbo.phieu_kho d ON d.phieu_id=l.phieu_id WHERE d.kho_id=@kho;
DELETE FROM dbo.phieu_kho WHERE kho_id=@kho;
DELETE c FROM dbo.chi_tiet_yeu_cau c JOIN dbo.yeu_cau_xuat y ON y.yeu_cau_id=c.yeu_cau_id WHERE y.kho_id=@kho;
DELETE FROM dbo.yeu_cau_xuat WHERE kho_id=@kho;
DELETE FROM dbo.lo_hang WHERE lo_hang_id IN(SELECT lo_hang_id FROM @lots);

IF EXISTS(SELECT 1 FROM dbo.phieu_kho WHERE kho_id=@kho) OR EXISTS(SELECT 1 FROM dbo.nhat_ky_kho WHERE kho_id=@kho)
 THROW 51204,'Con du lieu giao dich, huy.',1;
COMMIT TRANSACTION;
SELECT N'Đã xóa dữ liệu giao dịch DEMO01' AS ket_qua,(SELECT COUNT(*) FROM @lots) AS so_lo_da_xoa,
 (SELECT COUNT(*) FROM dbo.san_pham) AS so_nong_san_giu_nguyen,(SELECT COUNT(*) FROM dbo.doi_tac) AS so_doi_tac_giu_nguyen;

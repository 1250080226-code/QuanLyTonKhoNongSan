-- Read-only design query; sample fixture parameters must be replaced.
-- Preview is not a reservation. Posting must obtain the agreed product locks
-- in the Service transaction, then read and validate candidates again.
DECLARE @WarehouseId BIGINT = 1;
DECLARE @ProductId BIGINT = 1;
DECLARE @BusinessDate DATE = '20261106';

SELECT
    b.lo_hang_id,
    b.vi_tri_id,
    l.ma_lo,
    l.han_su_dung,
    r.thoi_diem_ghi_so AS received_at,
    b.so_luong_ton,
    b.phien_ban,
    p.nguyen_tac_xuat
FROM dbo.ton_kho AS b
INNER JOIN dbo.lo_hang AS l ON l.lo_hang_id = b.lo_hang_id
INNER JOIN dbo.san_pham AS p ON p.san_pham_id = l.san_pham_id
INNER JOIN dbo.don_vi_tinh AS u ON u.don_vi_id = p.don_vi_id
INNER JOIN dbo.vi_tri_kho AS loc ON loc.vi_tri_id = b.vi_tri_id
INNER JOIN dbo.kho AS w ON w.kho_id = loc.kho_id
INNER JOIN dbo.chi_tiet_phieu_nhap AS rl ON rl.lo_hang_id = l.lo_hang_id
INNER JOIN dbo.phieu_nhap AS r ON r.phieu_nhap_id = rl.phieu_nhap_id
WHERE loc.kho_id = @WarehouseId
  AND l.san_pham_id = @ProductId
  AND b.so_luong_ton > 0
  AND l.trang_thai_chat_luong = 'AVAILABLE'
  AND l.han_su_dung >= @BusinessDate
  AND r.trang_thai = 'POSTED'
  AND p.dang_hoat_dong = 1
  AND u.dang_hoat_dong = 1
  AND loc.dang_hoat_dong = 1
  AND w.dang_hoat_dong = 1
-- CASE deliberately omits expiry from FIFO priority while still excluding
-- expired lo_hang in WHERE. Stable tie-breakers make preview/test reproducible.
ORDER BY
    CASE WHEN p.nguyen_tac_xuat = 'FEFO' THEN l.han_su_dung END ASC,
    r.thoi_diem_ghi_so ASC,
    b.lo_hang_id ASC,
    b.vi_tri_id ASC;

# Bộ dữ liệu demo V18 (kho DEMO01)

Dựng lại dữ liệu giao dịch sạch cho kho DEMO01 để demo luồng xuất kho theo yêu cầu khách hàng và kiểm tra chất lượng. Kịch bản đi kèm: docs/kich-ban-demo-v18.md.

- **Giữ nguyên:** kho, vị trí, 10 nông sản DEMO và ảnh, nhóm hàng, đơn vị, nhà cung cấp, khách hàng, tài khoản.
- **Xóa rồi dựng lại:** phiếu nhập/xuất/kiểm kê, lô, tồn, nhật ký kho, đơn yêu cầu xuất, phiếu kiểm tra chất lượng của DEMO01.
- Dữ liệu được nạp **qua API của web**, nên đi đúng mọi quy tắc nghiệp vụ. Ngày sản xuất và hạn dùng tính theo **ngày chạy script**.

## Cách chạy (PowerShell, tại thư mục gốc project, backend đang chạy)

```powershell
# 1. Sao lưu (bắt buộc)
$f = "C:\Users\ASUS\Desktop\SQL SV2019\MSSQL15.MSSQLSERVER02\MSSQL\Backup\NongSanInventoryDev_before_demo_$(Get-Date -Format yyyyMMdd_HHmmss).bak"
sqlcmd -S tcp:127.0.0.1,1433 -E -C -b -Q "BACKUP DATABASE [NongSanInventoryDev] TO DISK=N'$f' WITH COPY_ONLY, CHECKSUM, INIT; RESTORE VERIFYONLY FROM DISK=N'$f' WITH CHECKSUM;"

# 2. Xóa dữ liệu giao dịch DEMO01
sqlcmd -S tcp:127.0.0.1,1433 -E -C -b -d NongSanInventoryDev -i database\sample-data\demo-v18\reset-demo01.sql

# 3. Nạp dữ liệu demo (mật khẩu chỉ nằm trong biến môi trường của phiên này)
$env:NONGSAN_ADMIN_PASSWORD = Read-Host 'Mật khẩu admin'
node database\sample-data\demo-v18\seed-demo.mjs
Remove-Item Env:NONGSAN_ADMIN_PASSWORD
```

Sau đó mở `http://127.0.0.1:5173` và nhấn Ctrl+F5.

## Kết quả nạp lần đầu (20/11/2026)

- Lần nạp đầu được làm sau khi đã sao lưu `NongSanInventoryDev_before_demo_reset_20261120_8244AFED-4ACD-4E00-B15E-D10EA4C8B877.bak`.
- Đã xóa 21 lô cũ, trong đó có lô bất thường 10.000.000.000 kg gạo và các lô hết hạn.
- Đã nạp:
  - 5 phiếu nhập, 14 lô (13 lô đã phân hạng, 1 lô xoài chưa phân hạng);
  - 1 phiếu xuất trực tiếp, 1 phiếu kiểm kê;
  - 5 đơn ở 4 trạng thái: Hoàn tất + đã thanh toán, Đang soạn, Đã duyệt, Chờ duyệt (2 đơn, trong đó 1 đơn thiếu hàng).
- Đối chiếu sổ sách: tồn khớp tổng biến động, không tồn âm, không xuất lô hết hạn hoặc cách ly.

Script reset tự dừng nếu không đúng database `NongSanInventory*`, nếu không có kho DEMO01, hoặc nếu lô của DEMO01 đang nằm ở kho khác. Script seed tự dừng nếu DEMO01 còn dữ liệu giao dịch. Nông sản `GAO_BC1911 – Gạo demo` (dữ liệu thử còn sót, không có tồn) không bị thay đổi.

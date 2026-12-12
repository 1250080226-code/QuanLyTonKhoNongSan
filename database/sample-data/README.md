# Dữ liệu mẫu nghiệp vụ trên máy phát triển

> **Ngày 20/11/2026:** dữ liệu giao dịch mô tả bên dưới (07/11) đã được thay bằng [bộ dữ liệu demo V18](demo-v18/README.md); danh mục giữ nguyên. Phần dưới đây là mốc lịch sử.

Đã bổ sung ngày **07/11/2026** theo yêu cầu vào database **NongSanInventoryDev**, kho **DEMO01 – Kho nông sản thử nghiệm**. Tên đối tác, địa chỉ, giá và nghiệp vụ là dữ liệu minh họa; không phải giao dịch thực tế. Các mã danh mục có tiền tố DEMO, ghi chú chứng từ có `[Dữ liệu mẫu DEMO01/2026-11-07]`.

## Nội dung đã thêm

| Mục | Số lượng | Ghi chú |
| --- | ---: | --- |
| Nhà cung cấp | 10 | DEMO_NCC01–DEMO_NCC10, tên có “(mẫu)” |
| Khách hàng | 10 | DEMO_KH01–DEMO_KH10, tên có “(mẫu)” |
| Vị trí kho | 10 | DEMO_A01–A05 và DEMO_B01–B05 |
| Phiếu nhập | 10 | Đã ghi sổ, mỗi phiếu 2 lô cùng nông sản, khác hạn dùng |
| Lô / số dư theo vị trí | 20 | Bao gồm một số dư 0 sau xuất hết lô |
| Phiếu xuất | 10 | Đã ghi sổ AUTO theo FEFO, không trừ tồn âm |
| Phiếu kiểm kê | 10 | 9 đã ghi sổ, 1 nháp lưu 1/2 dòng để thử tiếp tục |
| Biến động kho | 40 | 20 nhập, 11 phân bổ xuất, 9 điều chỉnh kiểm kê |
| Lịch sử chất lượng | 4 | Cách ly/khôi phục gạo lứt, cách ly xoài, đánh dấu thanh long hỏng |

Giữ nguyên 10 nông sản và ảnh, 4 nhóm hàng, đơn vị KG, kho hiện có và tài khoản/quyền. Không tạo thêm tài khoản hoặc mật khẩu demo.

## Số tồn ngay sau nạp mẫu

Đơn vị chung là KG; giá nhập dùng để minh họa, không phải giá thị trường.

| Nông sản | Tổng nhập | Tổng xuất | Điều chỉnh đã ghi sổ | Tồn vật lý |
| --- | ---: | ---: | ---: | ---: |
| Gạo ST25 | 350 | 80 | -2 | 268 |
| Gạo lứt | 160 | 25 | -1 | 134 |
| Cà phê nhân Robusta | 150 | 30 | -2 | 118 |
| Hạt điều thô | 100 | 20 | -3 | 77 |
| Hồ tiêu đen | 45 | 30 | -1 | 14 |
| Xoài cát Hòa Lộc | 70 | 25 | -2 | 43 |
| Thanh long ruột đỏ | 60 | 25 | -2 | 33 |
| Chuối già Nam Mỹ | 75 | 30 | -2 | 43 |
| Bắp ngọt | 35 | 15 | -1 | 19 |
| Khoai lang Nhật | 90 | 30 | 0 | 60 |
| **Tổng KG** | **1.135** | **310** | **-16** | **809** |

Tồn vật lý 809 KG, có thể xuất 788 KG; 13 KG xoài cách ly và 8 KG thanh long hỏng vẫn nằm trong tồn vật lý. Giá trị tồn vật lý 37.953.000 VND, giá trị đủ điều kiện 37.208.000 VND. Có 5 sản phẩm dưới ngưỡng và 9 dòng cận hạn dưới 30 ngày tại ngày nạp. Các cảnh báo thay đổi theo ngày và các giao dịch tiếp theo.

Không nạp lô đã hết hạn hoặc sửa lùi ngày ghi sổ để tạo báo cáo giả. Lô xoài gần nhất có EXP 07/11/2026; ngày tiếp theo có thể xuất hiện trong nhóm hết hạn nếu vẫn còn tồn. Kiểm kê dùng hao hụt tự nhiên, hư hỏng, sai số kiểm đếm và lý do khác để phân biệt báo cáo.

## Xem và thử trên web

Mở `http://127.0.0.1:5173`, tải lại trang và chọn kho DEMO01. Xem Nhà cung cấp/Khách hàng/Vị trí, Nhập kho, Xuất kho, Kiểm kê, Tồn kho, Lịch sử biến động, Chất lượng lô, Tổng quan và Báo cáo. Trong Kiểm kê, phiếu nháp của Khoai lang Nhật đã lưu 1/2 dòng để tiếp tục đếm; phiếu chưa ghi sổ không đổi tồn. Các phiếu đã ghi sổ tải PDF được, báo cáo có thể tải Excel.

Đã sao lưu COPY_ONLY/CHECKSUM và RESTORE VERIFYONLY trước khi thêm. Dữ liệu được ghi qua API nghiệp vụ, không INSERT số dư trực tiếp. Đối chiếu độc lập SQL Server: không tồn âm, số dư bằng tổng sổ, hash 10 ảnh và các danh mục/tài khoản cũ không đổi. Bằng chứng cục bộ trong `.verification/sample-data-results.json`, `sample-sql-validation.json`, `sample-data-backup.json`; không đưa mật khẩu/token vào tài liệu. Bản sao lưu chưa thử phục hồi thực tế.

# Phần mềm quản lý tồn kho nông sản

Đồ án chuyên ngành Tin học Môi trường – Trường ĐH Tài nguyên và Môi trường TP.HCM.

- **Sinh viên:** Nguyễn Ngọc Cát Tường – MSSV 1250080226 – Lớp 12_ĐH_THMT
- **GVHD:** ThS. Ngô Tân Khai

Ứng dụng web giúp kho nông sản quản lý hàng theo **lô và hạn sử dụng**: nhập kho, xuất kho ưu tiên lô sắp hết hạn (FEFO), kiểm kê, kiểm tra chất lượng, theo dõi tồn kho và xuất báo cáo PDF/Excel.

## Chức năng chính

- **Phân quyền:** ADMIN, Quản lý kho, Nhân viên; mỗi người chỉ thao tác trên kho được cấp.
- **Danh mục:** nông sản, nhóm hàng, đơn vị tính, nhà cung cấp, khách hàng, kho và vị trí kho.
- **Nhập kho theo lô:** ghi nhận ngày sản xuất, hạn sử dụng, vị trí; in tem QR.
- **Xuất kho FEFO/FIFO:** ưu tiên lô sắp hết hạn, chặn xuất vượt tồn.
- **Yêu cầu xuất của khách hàng:** giữ hàng, duyệt, xác nhận thanh toán, xuất kho.
- **Kiểm tra chất lượng:** kiểm tra khi nhập, định kỳ, trước khi xuất; phân hạng loại 1/loại 2.
- **Kiểm kê:** đối chiếu tồn thực tế, ghi nhận hao hụt.
- **Báo cáo:** tồn kho, cảnh báo hết hạn/tồn thấp, Dashboard, xuất PDF/Excel.
- **Trang công khai:** khách xem danh mục sản phẩm không cần đăng nhập.

## Công nghệ

| Thành phần | Công nghệ |
| --- | --- |
| Backend | Java 25, Spring Boot 3.5 (Web, Data JPA, Security/JWT, Validation), Flyway, PDFBox |
| Cơ sở dữ liệu | Microsoft SQL Server 2019 |
| Frontend | React 18, React Router 7, Vite 6, Tailwind CSS, Recharts, Axios |
| Kiểm thử | JUnit (unit + tích hợp SQL Server), Vitest |

## Cấu trúc dự án

```
QuanLyTonKhoNongSan/
├── backend/                    # API Spring Boot
│   └── src/main/
│       ├── java/.../inventory/
│       │   ├── auth/           # Đăng nhập, JWT, phân quyền
│       │   ├── catalog/        # Danh mục, kho, vị trí
│       │   ├── receipt/        # Nhập kho
│       │   ├── issue/          # Xuất kho FEFO/FIFO
│       │   ├── request/        # Yêu cầu xuất của khách
│       │   ├── quality/        # Kiểm tra chất lượng
│       │   ├── count/          # Kiểm kê, hao hụt
│       │   ├── inventory/      # Lô hàng, tồn kho
│       │   └── report/         # Báo cáo, PDF/Excel
│       └── resources/db/migration/   # Script CSDL (Flyway)
├── frontend/src/               # Giao diện React
│   ├── pages/                  # Đăng nhập, người dùng, danh mục, kho
│   ├── operations/             # Phiếu nhập, xuất, kiểm kê
│   ├── reports/                # Dashboard, báo cáo
│   └── public/                 # Trang công khai
├── database/                   # Script SQL, dữ liệu và ảnh mẫu
└── scripts/                    # Script chạy Backend/Frontend
```

## Cài đặt và chạy

Yêu cầu: JDK 25, Node.js ≥ 20.19, SQL Server 2019.

1. Tạo database trống `NongSanInventoryDev`. Các bảng được Flyway tạo tự động khi chạy Backend.
2. Sao chép `backend/.env.example` thành `backend/.env`, điền chuỗi kết nối, khóa JWT và mật khẩu admin.
3. Chạy Backend (cổng 8080):
   ```powershell
   .\scripts\start-backend.ps1 -Build
   ```
4. Cài thư viện Frontend (chỉ lần đầu, khi Frontend chưa chạy):
   ```powershell
   cd frontend; npm ci; cd ..
   ```
5. Chạy Frontend (cổng 5173) ở terminal khác:
   ```powershell
   .\scripts\start-frontend.ps1
   ```
6. Mở http://127.0.0.1:5173, đăng nhập `admin` với mật khẩu đã đặt trong `.env`.

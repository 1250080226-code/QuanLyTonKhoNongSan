# Backend Spring Boot

Đã triển khai tài khoản/JWT, danh mục/ảnh, nhập/xuất/kiểm kê, chất lượng lô/audit, tra cứu chứng từ/tồn, Dashboard/cảnh báo, báo cáo nhập–xuất–tồn/hao hụt, PDF và Excel theo quyền. Xem hướng dẫn nghiệp vụ.

## Công nghệ và cấu trúc

Java 25; Spring Boot 3.5.16; Spring Web, Data JPA, Security OAuth2 Resource Server, Validation; Flyway 11.7.2; Microsoft JDBC 12.10.2.jre11. Maven Wrapper 3.3.4 ghim Maven 3.9.11 và checksum distribution. Không dùng H2 cho test SQL Server.

`auth/` quản lý tài khoản; `catalog/` quản lý danh mục/ảnh; `receipt/`, `issue/`, `count/` quản lý chứng từ; `inventory/` cung cấp khóa, số dư/sổ, chất lượng lô và bộ lọc; `report/` chứa báo cáo và xuất file. Flyway V1–V4 nằm ở `src/main/resources/db/migration/`; V3 thêm audit chất lượng, V4 thêm logo nhà cung cấp tùy chọn. Xem hợp đồng ảnh và kiểm chứng. PDFBox 3.0.8 và Noto Sans OFL nhúng hỗ trợ tiếng Việt; Excel là OOXML không macro. Hibernate chỉ `validate`.

## Chạy trên máy hiện tại

Từ thư mục gốc dự án, mở hai terminal:

```powershell
.\scripts\start-backend.ps1
```

```powershell
.\scripts\start-frontend.ps1
```

Frontend: `http://127.0.0.1:5173`; Backend: `http://127.0.0.1:8080/api/v1`; health: `/api/v1/health`.

Database phát triển đã tạo riêng: `NongSanInventoryDev` trên instance SQL Server 2019 `MSSQLSERVER02`, TCP 1433, Windows Authentication. Database có extended property đánh dấu dự án; các database trước đó không bị sửa. Kho `DEMO01` đã được bổ sung [dữ liệu mẫu nghiệp vụ](../database/sample-data/README.md) ngày 07/11/2026 qua API nhập/xuất/kiểm kê, có tồn và báo cáo để dùng thử.

Tên đăng nhập ban đầu là **admin**. Mật khẩu được sinh ngẫu nhiên, lưu tại dòng `INVENTORY_ADMIN_PASSWORD` trong **backend/.env** trên máy, không in trong log hoặc tài liệu. Chỉ mở tệp đó cục bộ để lấy mật khẩu. Đổi mật khẩu trên giao diện sẽ vô hiệu hóa các token cũ; bootstrap không ghi đè mật khẩu của tài khoản đã tồn tại.

Sau khi sửa mã Backend, dùng `start-backend.ps1 -Build` để tạo lại JAR. Dừng tiến trình đang chạy trước khi build/cài dependency trên Windows để tránh khóa tệp. Lệnh start build có thể bỏ qua test để khởi động nhanh; việc xác minh riêng dùng lệnh bên dưới.

## Kiểm thử

```powershell
.\scripts\test-backend.ps1
```

Script dùng JDK 25, Maven Wrapper và Windows Authentication; tạo database có tên `NongSanInventory_Test_<GUID>`, đánh dấu riêng, chạy Flyway + unit/integration test rồi chỉ dọn database có đúng tên và dấu sở hữu của lần chạy. Cần quyền CREATE DATABASE trên SQL Server cục bộ. Không chạy test vào database phát triển hoặc database có dữ liệu thật.

Artifact kiểm tra có tên riêng `nongsan-inventory-verification.jar`, tránh đổi tên JAR đang được tiến trình runtime giữ trên Windows. Để dừng các server nền đã được ghi nhận trong phiên này, dùng `scripts/stop-dev.ps1` từ gốc; `-BackendOnly` hoặc `-FrontendOnly` giới hạn thành phần cần dừng. Script không dừng tiến trình chỉ dựa trên một PID chưa xác minh.

Chạy một ca tích hợp:

```powershell
.\scripts\test-backend.ps1 -IntegrationTest 'AuthSqlServerIT#revokesEveryPreviouslyIssuedTokenOnLogout'
```

Unit test không cần database, từ `backend/` sau khi cấu hình JDK 25:

```powershell
.\mvnw.cmd test
```

Máy hiện tại có toolchain riêng tại `.tools/toolchain.json`, không thay JAVA_HOME hoặc JDK toàn máy. Scripts đặt biến môi trường trong tiến trình gọi để dùng toolchain đó. Trên máy khác có thể đặt JAVA_HOME trỏ JDK 25; Maven Wrapper tự lấy bản Maven đã ghim.

## Cấu hình trên máy khác

1. Cài/sử dụng JDK 25, Node đáp ứng Frontend và SQL Server 2019; cấu hình JAVA_HOME.
2. Tạo database phát triển mới/trống, xác định đúng JDBC URL; không dùng Hibernate update hoặc Flyway baseline để nhận nhầm database đang có.
3. Sao chép `.env.example` thành `.env`, điền URL, key JWT ngẫu nhiên ít nhất 32 byte Base64 và mật khẩu bootstrap ít nhất 12 ký tự, tối đa 72 byte UTF-8. Tệp thật đã bị gitignore.
4. Windows Authentication cần DLL `mssql-jdbc_auth-12.10.2.x64.dll` khớp JDBC driver. Đặt trong `.tools/sqljdbc-auth` hoặc cấu hình `INVENTORY_JDBC_AUTH_DIR`. SQL Authentication có thể dùng username/password riêng trong biến môi trường và bỏ integratedSecurity khỏi URL.
5. `trustServerCertificate=true` là cấu hình localhost hiện tại; môi trường có chứng thư xác thực cần cấu hình TLS tương ứng.

`initialize-dev.ps1` là helper cho máy SQL Server cục bộ: tạo đúng database phát triển riêng và sinh `.env` khi chưa có. Nó không ghi đè `.env` đã tồn tại và không nhận database trùng tên nếu thiếu dấu dự án.

## Giới hạn hiện tại

Rate limit đăng nhập dùng bộ nhớ của một instance, 10 lần/IP/15 phút; không tin X-Forwarded-For tự khai. Chưa có refresh token hoặc khôi phục mật khẩu qua email. Đã có UI quản trị người dùng và Service nhập/xuất/kiểm kê; kiểm thử xuất đồng thời trên các giao dịch/kết nối SQL Server độc lập. Không có tài khoản/mật khẩu mặc định được commit. Dashboard và PDF/Excel còn là thiết kế.

Xem hợp đồng API, kết quả kiểm tra và ghi nhận dependency.

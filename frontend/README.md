# Frontend React

React 18.3.1, React Router 7.18.5, Axios 1.21.0, Vite 6.4.5. Dashboard dùng Tailwind CSS 3.4.19, Lucide React 1.70.0, Recharts 3.3.0 và font Inter tự host. Mã nguồn JavaScript/JSX; Tailwind tắt Preflight, dùng token riêng để tích hợp với stylesheet hiện có. Dashboard được tải riêng tại `/tong-quan`.

Xem lộ trình UI, cấu trúc code và đấu nối dữ liệu. Dashboard lấy dữ liệu thật từ Backend; biểu đồ theo ngày Việt Nam và từng đơn vị. Giới hạn tổng hợp tại Frontend là 5.000 dòng mỗi nguồn; không hiển thị biểu đồ bị cắt khi vượt giới hạn.

Đã có Layout/Sidebar/menu mobile, Quick Search, cảnh báo, dialog nhập/xuất/kiểm kê, FEFO, lô/in QR–Code128, preview PDF/XLSX, duyệt phiếu, công nợ/thanh toán và giá bán/doanh thu. Hướng dẫn hiện hành V11. Hiện có 53 test Frontend. Thư viện preview/tem tải riêng và được khai báo optimizeDeps để tránh Vite reload phiên ở lần mở đầu.

## Cài và chạy

Node yêu cầu >=20.19 theo package.json sau khi nâng React Router 7. Bản hiện tại được build/test bằng Node 24.14.0 đang có trên máy. npm được ghim 10.8.2, lockfile version 3.

Từ thư mục `frontend/`, dừng Vite trước khi cài sạch trên Windows:

```powershell
npx --yes --package=npm@10.8.2 -- npm ci --ignore-scripts
npx --yes --package=npm@10.8.2 -- npm run dev
```

Từ thư mục gốc có thể dùng `scripts/start-frontend.ps1` sau khi đã cài dependency. Server bind `127.0.0.1:5173`, không tự đổi cổng nếu cổng đang được dùng. Vite proxy `/api` tới Backend `127.0.0.1:8080`.

## Kiểm tra

```powershell
npx --yes --package=npm@10.8.2 -- npm test
npx --yes --package=npm@10.8.2 -- npm run lint
npx --yes --package=npm@10.8.2 -- npm run build
npx --yes --package=npm@10.8.2 -- npm audit
npx --yes --package=npm@10.8.2 -- npm audit signatures
```

Test runner là node:test, không cần Vitest/JSDOM. `.npmrc` tắt lifecycle scripts từ dependency. Build đã xác nhận esbuild/rollup hoạt động với các package nền tảng đã cài qua lockfile.

## Luồng hiện có

- `/login`: đăng nhập, hiện/ẩn mật khẩu, lỗi xác thực, trạng thái chờ.
- `/`: kho được cấp theo dữ liệu/quyền API; ADMIN tạo/sửa kho, xem kho ngừng dùng.
- `/nong-san`, `/nhom-hang`, `/don-vi-tinh`: tạo/sửa/ngừng hoạt động, tìm kiếm/lọc/phân trang; STAFF chỉ đọc. FEFO/FIFO được áp dụng khi xuất tự động.
- Trong form nông sản, mục **Ảnh đại diện (không bắt buộc)** nhận một ảnh PNG/JPEG tối đa 2 MB. Chọn ảnh để xem trước, chọn **Lưu thông tin** để lưu cùng sản phẩm; dùng **Gỡ ảnh** rồi lưu để bỏ ảnh. Ảnh hợp lệ có tối đa 4096 px mỗi chiều và 12 triệu điểm ảnh. Danh sách hiển thị ảnh nhỏ cạnh mã/tên; khi chưa có hoặc không tải được ảnh sẽ hiện biểu tượng mặc định.
- `/nha-cung-cap`, `/khach-hang`, `/vi-tri-kho`: đối tác và vị trí khu/kệ/tầng, kiểm tra phạm vi kho tại API.
- Nhóm hàng có icon theo tên; nhà cung cấp có logo PNG/JPEG tùy chọn, xem trước/tải/gỡ trong form, biểu tượng mặc định khi trống. Vị trí kho có chế độ **Sơ đồ kho** phân cấp Khu → Kệ → Tầng, lọc/tìm và hộp chi tiết; tải đủ các trang vị trí. Xem hướng dẫn và kết quả kiểm tra.
- `/nguoi-dung`: dành cho ADMIN, tạo/cập nhật tài khoản, vai trò và kho. Chỉnh sửa tài khoản hiện hành yêu cầu đăng nhập lại.
- `/tai-khoan`: thông tin cá nhân và đổi mật khẩu. Thành công yêu cầu đăng nhập lại.
- `/nhap-kho`, `/xuat-kho`, `/kiem-ke`: nháp, chi tiết, ghi sổ/hủy theo quyền; ảnh nông sản, xem trước/chọn lô, chênh lệch/lý do kiểm kê và thông báo xung đột.
- `/ton-kho`: số dư theo lô/vị trí, lọc nông sản và lịch sử nguồn chứng từ; trường giá do server giới hạn theo vai trò.

- `/chat-luong-lo`: tra cứu, lịch sử; Quản lý/ADMIN đổi chất lượng có lý do/version, giữ số lượng vật lý.
- `/tong-quan`: Dashboard dành cho Quản lý/ADMIN, nhóm hạn, thiếu tồn, giá trị và biến động theo đơn vị.
- `/bao-cao`: tồn hiện tại, cận hạn/hết hạn, thiếu ngưỡng; Quản lý/ADMIN có thêm nhập–xuất–tồn theo kỳ, hao hụt và Excel.
- Chi tiết phiếu POSTED có Tải PDF/in phiếu theo quyền giá của tài khoản. Kiểm kê cho chọn phạm vi, lưu từng phần và tiếp tục; các danh sách phiếu có tìm/lọc trạng thái/ngày/đối tác.

Hướng dẫn nghiệp vụ mô tả các bước chuẩn bị và thao tác đầy đủ.

Token chỉ giữ trong memory, không lưu localStorage/sessionStorage; reload cần đăng nhập lại. Axios kiểm tra origin và prefix API trước khi gắn token; không gắn token cũ cho `/auth/login`; chỉ xử lý 401 của phiên hiện hành. Toàn bộ route điều hướng là đường dẫn nội bộ cố định, không nhận returnUrl từ query.

Không đặt signing key, mật khẩu hoặc JDBC URL vào biến `VITE_*` vì các giá trị này được đưa vào bundle. `VITE_API_BASE_URL` chỉ dùng khi cần đổi địa chỉ API công khai.

Xem thiết kế UI, ghi nhận dependency và kết quả kiểm tra.

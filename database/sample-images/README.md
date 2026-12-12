# Ảnh minh họa cho 10 nông sản mẫu

Bộ ảnh được tạo bằng công cụ ImageGen tích hợp, dùng cho dữ liệu minh họa DEMO_SP001–DEMO_SP010. Đây là ảnh minh họa AI theo loại nông sản, không phải ảnh chụp các lô hàng thực tế hoặc bằng chứng nhận diện giống.

Toàn bộ mô tả tạo ảnh nằm trong [prompts.json](prompts.json). Mỗi sản phẩm được tạo bằng một yêu cầu riêng. Ảnh gốc PNG được giữ nguyên; bản JPEG 320×320 là bản nhẹ để nạp qua API. Backend lưu bản PNG chuẩn hóa vào database.

| Mã sản phẩm | Nông sản | Ảnh gốc | Bản dùng trên web |
| --- | --- | --- | --- |
| DEMO_SP001 | Gạo ST25 | [PNG](gao-st25.png) | [JPEG](gao-st25.jpg) |
| DEMO_SP002 | Gạo lứt | [PNG](gao-lut.png) | [JPEG](gao-lut.jpg) |
| DEMO_SP003 | Cà phê nhân Robusta | [PNG](ca-phe-nhan-robusta.png) | [JPEG](ca-phe-nhan-robusta.jpg) |
| DEMO_SP004 | Hạt điều thô | [PNG](hat-dieu-tho.png) | [JPEG](hat-dieu-tho.jpg) |
| DEMO_SP005 | Hồ tiêu đen | [PNG](ho-tieu-den.png) | [JPEG](ho-tieu-den.jpg) |
| DEMO_SP006 | Xoài cát Hòa Lộc | [PNG](xoai-cat-hoa-loc.png) | [JPEG](xoai-cat-hoa-loc.jpg) |
| DEMO_SP007 | Thanh long ruột đỏ | [PNG](thanh-long-ruot-do.png) | [JPEG](thanh-long-ruot-do.jpg) |
| DEMO_SP008 | Chuối già Nam Mỹ | [PNG](chuoi-gia-nam-my.png) | [JPEG](chuoi-gia-nam-my.jpg) |
| DEMO_SP009 | Bắp ngọt | [PNG](bap-ngot.png) | [JPEG](bap-ngot.jpg) |
| DEMO_SP010 | Khoai lang Nhật | [PNG](khoai-lang-nhat.png) | [JPEG](khoai-lang-nhat.jpg) |

Ảnh được gắn qua API sản phẩm có xác thực và kiểm tra phiên bản; giữ nguyên mã, tên, nhóm, đơn vị, cấu hình xuất và tồn tối thiểu. Những sản phẩm đã có ảnh được giữ ảnh hiện hữu. Các file trong thư mục này không được mở thành URL ảnh công khai; web đọc ảnh từ API có xác thực.

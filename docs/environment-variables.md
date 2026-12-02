# Biến môi trường cho backend

Spring Boot đọc các giá trị này từ environment qua `application.properties`.
Không commit credentials thật hoặc dựa vào file `.env`; Spring Boot không tự
đọc `.env` mặc định.

## Bắt buộc khi khởi động

| Biến | Mục đích |
| --- | --- |
| `JWT_SECRET` | Khóa HS256 dùng chung để ký/xác minh JWT cho REST và Socket.IO; cần ít nhất 32 byte UTF-8. |
| `BOOTSTRAP_SUPER_ADMIN_EMAIL` | Email tạo/tìm tài khoản Super Admin ban đầu và email fallback cho các luồng admin. |
| `BOOTSTRAP_SUPER_ADMIN_PASSWORD` | Mật khẩu ban đầu, chỉ dùng khi tạo tài khoản bootstrap. |
| `REFUND_ENCRYPTION_KEY` | Khóa Base64 32 byte để mã hóa thông tin hoàn tiền; xem [refund-account-security.md](refund-account-security.md). |

Đổi `JWT_SECRET` sẽ làm JWT đang có mất hiệu lực, người dùng cần đăng nhập lại.
Khóa JWT trước đây từng được nhúng trong source; hãy tạo khóa mới và lưu ngoài
repository, không dùng lại khóa cũ.

## Credentials theo tính năng

| Biến | Mục đích |
| --- | --- |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | Kết nối PostgreSQL. |
| `CLOUD_NAME`, `CLOUD_API_KEY`, `CLOUD_API_SECRET` | Upload ảnh Cloudinary. |
| `NAME_EMAIL`, `MAIL_PASSWORD` | Tài khoản gửi SMTP. |
| `CLIENT_ID`, `API_KEY`, `CHECKSUM_KEY` | Thanh toán PayOS. |
| `CLIENT_ID_CHI`, `API_KEY_CHI`, `CHECKSUM_KEY_CHI` | Chi hộ PayOS. |
| `FRONTEND_URL` | URL frontend được cấu hình cho ứng dụng. |

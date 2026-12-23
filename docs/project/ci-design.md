# Thiết kế quy trình CI (bản nháp)

Chạy bằng GitHub Actions khi mở hoặc cập nhật PR vào `develop`, `main`.

| Bước | Việc | Công cụ đề xuất | Lỗi thì |
|---|---|---|---|
| 1. Kiểm tra mã | Định dạng, quy ước | ESLint (JavaScript) | Chặn gộp |
| 2. Kiểm thử | Unit và integration | `mvn verify`: JUnit 5, Mockito, Spring Boot Test với MySQL 8.4 | Chặn gộp |
| 3. Kiểm tra YAML | 4 tệp trong `docs/openapi` | Trình kiểm tra OpenAPI (đề xuất Spectral) | Chặn gộp |
| 4. Build ảnh | Image backend, nginx | `docker compose build` | Chặn gộp |

- Theo SRS mục 5.8. Tuần 1 chưa có mã nên chỉ bật được bước 3.
- Không đưa khóa bí mật vào tệp workflow; dùng GitHub Secrets.

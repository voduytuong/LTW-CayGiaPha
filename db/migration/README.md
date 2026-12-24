# Migration V1–V5 – Website Cây Gia Phả Tương Tác

- DBMS: MySQL 8.0.16+
- Chạy theo thứ tự V1 → V2 → V3 → V4 → V5 bằng Flyway.
- UUID dùng CHAR(36), thời gian UTC, soft delete bằng deleted_at.
- Các quan hệ cross-module được giữ là tham chiếu logic theo database-design.md.

## Lưu ý cần nhóm xác nhận
1. V3: các cột document_type, document_date, reference_code, achievement_date, graduation_year là phần cụ thể hóa do từ điển dữ liệu chưa liệt kê đầy đủ metadata.
2. V5: RSVP enum dùng PENDING/GOING/NOT_GOING/ATTENDED/CANCELLED; cần đối chiếu state diagram của module Events.
3. V2: death_report status dùng PENDING/CONFIRMED/REJECTED/CANCELLED do tài liệu thiết kế chưa chốt enum.
4. V1: users.date_of_birth cho phép NULL để tránh bắt buộc ngày sinh khi tạo tài khoản.
5. Chạy trên MySQL 8.0.16 trở lên để CHECK constraints được thực thi. Không dùng MariaDB nếu chưa kiểm tra tương thích generated columns/CHECK.
6. Các FK liên module (family_id, author_id, user_id, media_id...) là logic, được xác minh ở Service; chỉ FK nội bộ module được tạo vật lý.

Đây là bản migration đầu tiên dựa trên docs/database/database-design.md hiện có. Trước khi chạy trên dữ liệu thật, cần đối chiếu các enum/cột được nêu ở trên với ERD và SRS bản cuối.

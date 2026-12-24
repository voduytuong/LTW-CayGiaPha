# Danh mục loại thông báo (Notification Types)

- **Người phụ trách:** Người 6 – Nguyễn Thái Sơn (`modules.community`)
- **Mục đích:** Chuẩn hóa mã `notification_type` khi các module khác gọi interface `NotificationCommand.create(...)` (theo `CONTRIBUTING.md`, không module nào tự mở kết nối SSE).
- **Trạng thái:** Bản nháp 0.1 (`TODO / NEEDS CONFIRMATION`: đối chiếu lại danh sách mã enum chính thức trong SRS trước khi chốt migration `V4__community.sql`).

## Quy ước chung

- Mọi thông báo được lưu vào bảng `notification` trong cùng giao dịch nghiệp vụ (hoặc phát sự kiện `AFTER_COMMIT` để tránh đẩy SSE cho giao dịch bị rollback).
- Giao diện nhận qua luồng SSE (`GET /api/v1/notifications/stream`) hoặc tải qua `GET /api/v1/notifications`.
- Không đưa mật khẩu, token, mã đặt lại mật khẩu hay dữ liệu nhạy cảm vào `title`, `body` hoặc `payload`.

## Bảng loại thông báo dự kiến

| Mã (`notification_type`) | Module phát | Người nhận | Điều kiện kích hoạt | `payload` gợi ý | Mã FR |
|---|---|---|---|---|---|
| `JOIN_REQUEST_CREATED` | `auth` (Người 2) | Trưởng họ / Trưởng chi đúng phạm vi | Có yêu cầu gia nhập dòng họ mới | `{ joinRequestId, branchId }` | FR-12 |
| `JOIN_REQUEST_APPROVED` | `auth` (Người 2) | Người xin gia nhập | Yêu cầu gia nhập được duyệt | `{ familyId, branchId }` | FR-14 |
| `JOIN_REQUEST_REJECTED` | `auth` (Người 2) | Người xin gia nhập | Yêu cầu gia nhập bị từ chối | `{ familyId }` | FR-14 |
| `DEATH_REPORT_SUBMITTED` | `genealogy` (Người 3) | Người thân đủ điều kiện xác nhận | Con ruột gửi báo mất (thời hạn 7 ngày) | `{ deathReportId, personId }` | FR-30 |
| `DEATH_REPORT_RESOLVED` | `genealogy` (Người 3) | Người báo mất | Báo mất được xác nhận hoặc hết hạn | `{ deathReportId, status }` | FR-30 |
| `EVENT_REMINDER_24H` | `events` (Người 5) | Người đã đăng ký tham dự | Scheduler nhắc trước 24 giờ | `{ eventId }` | FR-58 |
| `EVENT_REMINDER_1H` | `events` (Người 5) | Người đã đăng ký tham dự | Scheduler nhắc trước 1 giờ | `{ eventId }` | FR-58 |
| `ANNIVERSARY_UPCOMING` | `events` (Người 5) | Thành viên dòng họ | Ngày giỗ âm lịch sắp tới (mốc 7 ngày / 30 ngày) | `{ eventId, memorialPersonId }` | FR-58, FR-64 |
| `POST_COMMENTED` | `community` (Người 6) | Tác giả bài viết | Có bình luận mới (trừ tự bình luận) | `{ postId, commentId }` | FR-66, FR-72 |
| `POST_REACTED` | `community` (Người 6) | Tác giả bài viết | Có cảm xúc mới (tùy chọn bật/tắt*) | `{ postId, reactionType }` | FR-67 |
| `ANNOUNCEMENT_PUBLISHED` | `community` (Người 6) | Thành viên thuộc phạm vi họ/chi | Trưởng họ/Trưởng chi đăng thông báo dòng họ | `{ announcementId, branchId }` | FR-69, FR-70 |
| `CONTENT_REPORT_CREATED` | `community` (Người 6) | Trưởng chi / Trưởng họ / QTV | Có báo cáo vi phạm mới | `{ reportId, targetType, targetId }` | FR-75 |
| `CONTENT_REPORT_RESOLVED` | `community` (Người 6) | Người báo cáo / tác giả* | Báo cáo được xử lý (`HIDDEN` / `DISMISSED`) | `{ reportId, status }` | FR-76, FR-77 |

> `*` **TODO / NEEDS CONFIRMATION:** Xác nhận với nhóm và SRS xem có gửi thông báo cho `POST_REACTED` và `CONTENT_REPORT_RESOLVED` để tránh làm phiền người dùng.

## Hợp đồng `NotificationCommand` (đề xuất phối hợp)

Các module khác chỉ phụ thuộc `com.giapha.modules.community.api.NotificationCommand`:
- `create(familyId, recipientId, type, title, body, payload)`: tạo 1 thông báo và phát `RealtimeEvent` sau khi `COMMIT`.
- `createBulk(familyId, recipientIds, type, title, body, payload)`: gửi cho nhiều người (ví dụ thông báo dòng họ, nhắc lịch giỗ).

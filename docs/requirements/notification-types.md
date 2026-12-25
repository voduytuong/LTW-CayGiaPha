# Danh mục loại thông báo (Notification Types)

- **Người phụ trách:** Sơn (`modules.community`)
- **Mục đích:** Chuẩn hóa mã `notification_type` khi các module khác gọi interface `NotificationCommand.create(...)` (theo `CONTRIBUTING.md`, không module nào tự mở kết nối SSE).
- **Trạng thái:** Đã cập nhật theo góp ý PR 11 và đối chiếu FR-72, FR-10, FR-11, FR-58, FR-64, FR-67, FR-69, FR-76.

## Quy ước chung và 4 sự kiện trên luồng SSE (SRS 5.6, SRS-36)

- Mọi thông báo lưu vào bảng `notification` (cột người nhận là `recipient_user_id`, chỉ mục `(recipient_user_id, created_at)` theo SRS-31) trong giao dịch nghiệp vụ và phát sự kiện `AFTER_COMMIT` để đẩy SSE.
- Không đưa mật khẩu, token, mã đặt lại mật khẩu hay dữ liệu nhạy cảm vào `title`, `body` hoặc `payload`.

| Tên sự kiện SSE | Dữ liệu (`data`) | Gửi cho ai | Khi nào gửi | Gắn `id` / gửi bù? | Mã FR / SRS |
|---|---|---|---|---|---|
| `notification` | Thông báo mới (`NotificationResponse`) | Người nhận thông báo | Sau khi giao dịch nghiệp vụ tạo thông báo `COMMIT` | Có `id`, gửi bù qua `lastEventId` | FR-72, FR-73, FR-74 |
| `unread-count` | `{ unreadCount }` | Người dùng đang mở luồng | Khi mở luồng, khi có thông báo mới hoặc khi đánh dấu đã đọc | Không gửi bù | FR-71, SRS 5.6 |
| `membership-changed` | `{ status, familyId, branchId }` | Tài khoản xin gia nhập vừa được xử lý | Ngay khi Trưởng họ / Trưởng chi duyệt hoặc từ chối yêu cầu gia nhập (giúp trang `pending.html` tự chuyển sang không gian dòng họ) | Không gửi bù | FR-75, SRS 5.6 |
| `pending-count` | `{ joinRequestCount, deathReportCount }` | **Chỉ Trưởng chi, Trưởng họ** (đếm theo phạm vi quản lý của người nhận) | Khi mở luồng SSE và mỗi khi số yêu cầu gia nhập hoặc số báo mất đang chờ thay đổi | **Không gắn `id`, không gửi bù** | FR-75, SRS-36 |

## Bảng loại thông báo theo FR-72

| Mã (`notification_type`) | Module phát | Người nhận | Điều kiện kích hoạt | Nội dung mẫu | Trang mở khi bấm (URL đích) | `payload` gợi ý | Mã FR |
|---|---|---|---|---|---|---|---|
| `JOIN_REQUEST_CREATED` | `auth` (Quân) | Trưởng họ / Trưởng chi đúng phạm vi | Có yêu cầu gia nhập dòng họ mới | "Nguyễn Văn A đã gửi yêu cầu gia nhập dòng họ." | `/join-requests.html` | `{ joinRequestId, branchId }` | FR-10, FR-72 |
| `JOIN_REQUEST_APPROVED` | `auth` (Quân) | Người xin gia nhập | Yêu cầu gia nhập được duyệt | "Yêu cầu gia nhập dòng họ của bạn đã được duyệt." | `/tree.html` | `{ familyId, branchId }` | FR-11, FR-72 |
| `JOIN_REQUEST_REJECTED` | `auth` (Quân) | Người xin gia nhập | Yêu cầu gia nhập bị từ chối | "Yêu cầu gia nhập dòng họ của bạn đã bị từ chối." | `/pending.html` | `{ familyId }` | FR-11, FR-72 |
| `DEATH_REPORT_SUBMITTED` | `genealogy` (Minh Hiếu) | Người thân đủ điều kiện xác nhận | Con ruột gửi báo mất (thời hạn 7 ngày) | "Có báo mất cần bạn xác nhận trong vòng 7 ngày." | `/person.html?id={personId}` | `{ deathReportId, personId }` | FR-30, FR-72 |
| `DEATH_REPORT_RESOLVED` | `genealogy` (Minh Hiếu) | Người báo mất | Báo mất được xác nhận hoặc hết hạn | "Báo mất đã được cập nhật trạng thái: {status}." | `/person.html?id={personId}` | `{ deathReportId, status }` | FR-30, FR-72 |
| `EVENT_REMINDER_24H` | `events` (Thùy Dương) | Người đã đăng ký tham dự | Scheduler nhắc trước 24 giờ | "Nhắc lịch: Sự kiện {title} diễn ra sau 24 giờ." | `/event.html?id={eventId}` | `{ eventId }` | FR-58, FR-72 |
| `EVENT_REMINDER_1H` | `events` (Thùy Dương) | Người đã đăng ký tham dự | Scheduler nhắc trước 1 giờ | "Nhắc lịch: Sự kiện {title} diễn ra sau 1 giờ." | `/event.html?id={eventId}` | `{ eventId }` | FR-58, FR-72 |
| `ANNIVERSARY_UPCOMING` | `events` (Thùy Dương) | Thành viên dòng họ | Ngày giỗ âm lịch sắp tới (**mốc nhắc 7 ngày**; mốc 30 ngày là tự tạo sự kiện theo FR-64) | "Sắp đến ngày giỗ của cụ {fullName} (còn 7 ngày)." | `/event.html?id={eventId}` | `{ eventId, memorialPersonId }` | FR-58, FR-64, FR-72 |
| `POST_COMMENTED` | `community` (Sơn) | Tác giả bài viết | Có bình luận mới (trừ tự bình luận) | "{authorName} đã bình luận bài viết của bạn." | `/feed.html?postId={postId}` | `{ postId, commentId }` | FR-67, FR-72 |
| `COMMENT_REPLIED` | `community` (Sơn) | Tác giả bình luận cha | Có người trả lời bình luận (trừ tự trả lời) | "{authorName} đã trả lời bình luận của bạn." | `/feed.html?postId={postId}#comment-{commentId}` | `{ postId, parentCommentId, commentId }` | FR-67, FR-72 |
| `ANNOUNCEMENT_PUBLISHED` | `community` (Sơn) | Thành viên thuộc phạm vi họ/chi | Trưởng họ/Trưởng chi đăng thông báo dòng họ (gồm cả thông báo ghim) | "Thông báo mới từ dòng họ: {title}." | `/announcements.html` | `{ announcementId, branchId }` | FR-69, FR-72 |
| `CONTENT_REPORT_CREATED` | `community` (Sơn) | Trưởng chi / Trưởng họ / QTV | Có báo cáo vi phạm mới | "Có báo cáo vi phạm mới cần xử lý ({targetType})." | `/reports.html` hoặc `/admin/moderation.html` | `{ reportId, targetType, targetId }` | FR-70, FR-72 |
| `CONTENT_REPORT_RESOLVED` | `community` (Sơn) | **Người báo cáo và tác giả nội dung** (FR-76) | Báo cáo được xử lý (`HIDDEN` / `DISMISSED`) | "Báo cáo vi phạm đã được xử lý: {status}." | `/notifications.html` | `{ reportId, status }` | FR-76, FR-72 |
| `CONTENT_MODERATED` | `community` (Sơn) | Tác giả nội dung | Nội dung bị ẩn hoặc được khôi phục | "Nội dung của bạn đã được {ẩn/khôi phục} bởi người quản lý." | `/feed.html?postId={targetId}` hoặc `/notifications.html` | `{ targetType, targetId, action }` | FR-72, FR-76 |

> Đã bỏ `POST_REACTED` vì FR-72 không yêu cầu thông báo khi thả cảm xúc.

## Hợp đồng `NotificationCommand` (đề xuất phối hợp)

Các module khác chỉ phụ thuộc `com.giapha.modules.community.api.NotificationCommand`:
- `create(familyId, recipientUserId, type, title, body, payload)`: tạo 1 thông báo và phát `RealtimeEvent` sau khi `COMMIT`.
- `createBulk(familyId, recipientUserIds, type, title, body, payload)`: gửi cho nhiều người (ví dụ thông báo dòng họ, nhắc lịch giỗ).

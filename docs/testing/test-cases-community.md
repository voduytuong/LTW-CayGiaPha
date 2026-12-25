# Test case: Cộng đồng, Thông báo tức thời, Tải tệp và Kiểm duyệt

Phần của **Sơn** đưa vào Test Plan bản 0.1. Phủ toàn bộ nhóm chức năng Community, Realtime (SSE), Upload Media và Moderation (**FR-65 đến FR-77, FR-85**; **UC13, UC16, UC17, UC23 phần thông báo, UC25**).

- **Trạng thái:** Chưa chạy (tuần 1 chưa có mã nguồn). Đã cập nhật đúng mã FR theo bảng đối chiếu SRS trong góp ý PR 11.
- **Quy ước dữ liệu:** Toàn bộ dùng dữ liệu giả. Ký hiệu tài khoản thống nhất với `test-cases-auth.md`:
  - `TV1`, `TV2`: Thành viên đã xác minh thuộc dòng họ A (chi 1 và chi 2).
  - `TC`: Trưởng chi (chi 1, dòng họ A).
  - `TH`: Trưởng họ (dòng họ A).
  - `TVB`: Thành viên đã xác minh thuộc dòng họ B.
  - `QTV`: Quản trị viên hệ thống.
  - `MOI`: Tài khoản chưa xác minh thuộc dòng họ nào.

## Danh sách Test Case (13 case)

| Mã TC | Mã FR | Module | Kịch bản kiểm thử | Tiền điều kiện | Các bước thực hiện | Dữ liệu kiểm thử | Kết quả mong đợi | Ưu tiên | Loại kiểm thử |
|---|---|---|---|---|---|---|---|---|---|
| TC-COM-01 | FR-65, FR-66 | Community | Đăng bài chọn đối tượng xem theo chi và kiểm tra quyền hiển thị | `TV1` (chi 1 họ A), `TV2` (chi 2 họ A), `TVB` (họ B) đã đăng nhập | 1. `TV1` tạo bài chọn đối tượng xem là Chi 1.<br>2. `TV1` xem bảng tin.<br>3. `TV2` xem bảng tin.<br>4. `TVB` gọi `GET /api/v1/posts/{id}`. | `postType`: `NORMAL`, `audience`: `BRANCH`, `branchId`: chi 1, `content`: "Họp chi 1 cuối tuần" | Tạo bài trả `201`. `TV1` thấy bài viết. `TV2` không thấy bài của chi 1. `TVB` nhận `403 PERM_001` (SRS-06). | Cao | Functional / Security |
| TC-COM-02 | FR-65 | Community | Từ chối đăng bài nội dung rỗng, bài Tin tức sai quyền và tài khoản chưa xác minh | `TV1` và `MOI` đã đăng nhập | 1. `TV1` gửi bài với `content` rỗng.<br>2. `TV1` (thành viên thường) đăng bài loại `NEWS`.<br>3. `MOI` gửi bài hợp lệ. | `content`: `"   "` (1); `postType`: `NEWS` (2); `"Xin chào"` (3) | Lần 1: `400 VALID_001`. Lần 2: `403 PERM_001` (Tin tức chỉ Trưởng chi/Trưởng họ đăng). Lần 3: `403 PERM_002`. | Trung bình | Validation / Auth |
| TC-COM-03 | FR-67, FR-72 | Community | Bình luận, trả lời bình luận và phát sinh thông báo | Có bài viết `P1` của `TV1` | 1. `TV2` bình luận vào `P1`.<br>2. `TV1` trả lời bình luận đó (`parentCommentId`).<br>3. Kiểm tra danh sách bình luận và thông báo của `TV1`, `TV2`. | `content`: "Nhất trí tham gia!" / "Cảm ơn bác!" | Tạo bình luận và trả lời trả `201`. Lưu đúng `parent_comment_id`. `TV1` nhận `POST_COMMENTED`, `TV2` nhận `COMMENT_REPLIED`. | Cao | Functional / Integration |
| TC-COM-04 | FR-68 | Community | Bày tỏ cảm xúc và đổi/bỏ cảm xúc không bị trùng lặp | Có bài viết `P1` của `TV1`, `TV2` đã đăng nhập | 1. `TV2` thả cảm xúc `LIKE` vào `P1`.<br>2. `TV2` đổi sang `LOVE`.<br>3. `TV2` bỏ cảm xúc (`DELETE`). | `reactionType`: `LIKE`, `LOVE` (đề xuất enum) | Chỉ tồn tại tối đa 1 bản ghi cảm xúc hiệu lực cho cặp (`P1`, `TV2`). Số lượng cảm xúc cập nhật chính xác, không nhân đôi. | Trung bình | Functional |
| TC-COM-05 | FR-69 | Community | Trưởng họ đăng thông báo dòng họ và ghim lên đầu | `TH` và `TV1` đã đăng nhập | 1. `TV1` thử gọi API đăng thông báo dòng họ.<br>2. `TH` đăng thông báo và chọn ghim.<br>3. `TV1` mở `announcements.html`. | `title`: "Thông báo họp họ Xuân 2027", `isPinned`: `true` | Lần 1: `403 PERM_001`. Lần 2: `201`. Lần 3: thông báo đã ghim hiển thị ở vị trí đầu danh sách cho `TV1`. | Cao | Functional / Auth |
| TC-COM-06 | FR-71, FR-72 | Notification | Xem thông báo phân trang, số chưa đọc và đánh dấu đã đọc | `TV1` có ít nhất 2 thông báo chưa đọc, `TVB` thuộc họ B | 1. `TV1` gọi `GET /api/v1/notifications?page=0&size=20` và `GET /api/v1/notifications/unread-count`.<br>2. `TV1` đánh dấu đã đọc 1 thông báo.<br>3. `TVB` thử đánh dấu đã đọc thông báo của `TV1`. | `page=0, size=20` | Lần 1: `200`, phân trang phẳng, `unreadCount >= 2`. Lần 2: `200`, `isRead=true`, `unreadCount` giảm 1. Lần 3: `403 PERM_001`. | Cao | Functional / Security |
| TC-COM-07 | FR-73 | Realtime (SSE) | Xin vé SSE hạn 60 giây, mở luồng và nhận thông báo tức thời (< 2s) | `TV1` đang mở `feed.html` (kết nối SSE thành công) | 1. Quan sát request `POST /api/v1/notifications/stream-tickets`.<br>2. Quan sát URL mở `EventSource`.<br>3. `TH` tạo thông báo dòng họ mới. | Vé là JWT ngắn hạn (TTL 60s) | Vé trả `201`; URL `EventSource` **không chứa access token** trên query string. Sau khi `TH` commit, trình duyệt `TV1` nhận sự kiện `notification` và `unread-count` trong vòng **< 2 giây** không cần tải lại trang. | Cao | Realtime / Security |
| TC-COM-08 | FR-74 | Realtime (SSE) | Tự kết nối lại (< 5s), giữ kết nối heartbeat và nhận bù qua `lastEventId` | `TV1` đã kết nối SSE, lưu `lastEventId` của thông báo gần nhất | 1. Chờ > 25 giây khi không có sự kiện.<br>2. Ngắt mạng trình duyệt `TV1`.<br>3. Khi mất mạng, tạo 2 thông báo mới cho `TV1`.<br>4. Bật lại mạng. | `lastEventId`: ID sự kiện cuối trước khi rớt mạng | Sau 25s kết nối vẫn sống nhờ heartbeat. Sau khi có mạng lại, client xin vé mới và reconnect trong **< 5 giây**, nhận bù đầy đủ 2 thông báo bị lỡ đúng thứ tự. | Cao | Realtime / Reliability |
| TC-COM-09 | FR-65, NFR-20 | Media Upload | Tải ảnh hợp lệ, từ chối tệp quá dung lượng và tệp giả mạo định dạng | `TV1` đã đăng nhập; chuẩn bị 3 tệp: ảnh PNG 2 MB, ảnh PNG 6 MB, tệp text đổi đuôi `.jpg` | 1. Tải ảnh PNG 2 MB.<br>2. Tải ảnh PNG 6 MB.<br>3. Tải tệp đổi đuôi `.jpg` (magic bytes sai). | 2 MB PNG (hợp lệ), 6 MB PNG (> 5 MB), `fake.jpg` | Tệp 1: `201`, lưu tên UUID ngoài webroot, đọc qua `GET /api/v1/media/{id}/content`. Tệp 2: `413 FILE_001`. Tệp 3: `415 FILE_002`. | Cao | Security / Upload |
| TC-COM-10 | FR-70 | Moderation | Thành viên báo cáo nội dung vi phạm (bài viết/bình luận/sự kiện/thông báo) | Có bài viết `P1`, `TV2` đã đăng nhập | 1. `TV2` gửi báo cáo vi phạm cho `P1` kèm lý do.<br>2. `TV2` gửi lại báo cáo thứ 2 cho cùng `P1`.<br>3. `TVB` (họ B) thử báo cáo `P1`. | `targetType`: `POST`, `targetId`: `P1`, `reason`: "Nội dung không phù hợp" | Lần 1: `201`, trạng thái `PENDING`. Lần 2: `409 CONFLICT_001`. Lần 3: `403 PERM_001`. | Cao | Functional / Security |
| TC-COM-11 | FR-76, FR-77, FR-85 | Moderation | Trưởng họ / QTV ẩn nội dung, khôi phục nội dung đã ẩn và ghi nhật ký | Có báo cáo `R1` trạng thái `PENDING` gắn bài `P1` | 1. `TV1` gọi API xử lý `R1`.<br>2. `TH` (hoặc `QTV`) chọn `HIDDEN` cho `R1`.<br>3. `TH` chọn `RESTORE` để khôi phục `P1`.<br>4. `QTV` kiểm tra `audit_log`. | Quyết định: `HIDDEN`, sau đó `RESTORE` | Lần 1: `403 PERM_001`. Lần 2: `200`, `P1` bị ẩn, gửi thông báo cho người báo cáo & tác giả (FR-76). Lần 3: `200`, `P1` hiện lại. Lần 4: đủ dòng `audit_log`. | Cao | Functional / Audit |
| TC-COM-12 | FR-76, FR-77, FR-85 | Moderation | Bỏ qua báo cáo (`DISMISSED`) và gỡ bình luận vi phạm | Có báo cáo `R2` (`PENDING`) và bình luận vi phạm `C1` | 1. `TH` (hoặc `TC` đúng phạm vi chi) chọn `DISMISSED` cho `R2`.<br>2. `TH` gọi `DELETE /api/v1/comments/{C1}`. | Quyết định: `DISMISSED`, ghi chú xử lý | Lần 1: `200`, `R2.status = DISMISSED`, bài gốc giữ nguyên. Lần 2: `200`, `C1` bị gỡ mềm và ghi `audit_log`. | Trung bình | Functional |
| TC-COM-13 | FR-75 | Realtime (SSE) | Cập nhật tức thời trang Đang chờ duyệt và số yêu cầu gia nhập chờ | `MOI` đang mở `pending.html`, `TH` đang mở `join-requests.html` (cả hai đã kết nối SSE) | 1. `MOI` gửi yêu cầu gia nhập dòng họ A (FR-10).<br>2. Quan sát số yêu cầu chờ trên thanh bên của `TH`.<br>3. `TH` duyệt yêu cầu của `MOI` (FR-11).<br>4. Quan sát trang `pending.html` của `MOI`. | Yêu cầu gia nhập hợp lệ của `MOI` | Số yêu cầu chờ phía `TH` tự tăng mà không cần reload. Sau khi `TH` duyệt, trang `pending.html` của `MOI` tự chuyển sang không gian dòng họ (hoặc cập nhật trạng thái) qua SSE trong < 2 giây. | Cao | Realtime / Integration |

## Bảng truy vết phần Sơn (đã sửa đúng theo SRS)

| Mã FR | Nội dung đúng theo SRS | Test case |
|---|---|---|
| FR-65 | Đăng bài viết (Thường / Tin tức) | TC-COM-01, TC-COM-02, TC-COM-09 |
| FR-66 | Chọn người xem bài | TC-COM-01 |
| FR-67 | Bình luận và trả lời bình luận | TC-COM-03 |
| FR-68 | Cảm xúc | TC-COM-04 |
| FR-69 | Đăng thông báo dòng họ (gồm cả ghim lên đầu) | TC-COM-05 |
| FR-70 | Báo cáo vi phạm | TC-COM-10 |
| FR-71 | Xem thông báo, số chưa đọc và đánh dấu đã đọc | TC-COM-06 |
| FR-72 | Sinh thông báo cho các sự kiện nghiệp vụ | TC-COM-03, TC-COM-06 |
| FR-73 | Thông báo tức thời qua SSE (< 2s) | TC-COM-07 |
| FR-74 | Kết nối lại, heartbeat 25s, nhận bù `lastEventId` | TC-COM-08 |
| FR-75 | Cập nhật tức thời khác (trang Đang chờ duyệt, số yêu cầu chờ) | TC-COM-13 |
| FR-76 | Xử lý báo cáo (ẩn, bỏ qua, khôi phục; gửi TB cho người báo & tác giả) | TC-COM-11, TC-COM-12 |
| FR-77 | Gỡ nội dung / bình luận vi phạm | TC-COM-11, TC-COM-12 |
| FR-85 | Kiểm duyệt nội dung phía quản trị | TC-COM-11, TC-COM-12 |

# Test case: Cộng đồng, Thông báo tức thời, Tải tệp và Kiểm duyệt

Phần của **Người 6 (Thái Sơn)** đưa vào Test Plan bản 0.1. Phủ nhóm chức năng Community, Realtime (SSE), Upload Media và Moderation (**FR-65 đến FR-77, FR-85**; **UC13, UC16, UC17, UC23 phần thông báo, UC25**).

- **Trạng thái:** Chưa chạy (Sprint 1 chưa có mã nguồn).
- **Quy ước dữ liệu:** Toàn bộ dùng dữ liệu giả. Ký hiệu tài khoản thống nhất với `test-cases-auth.md`:
  - `TV1`, `TV2`: Thành viên đã xác minh thuộc dòng họ A (chi 1 và chi 2).
  - `TC`: Trưởng chi (chi 1, dòng họ A).
  - `TH`: Trưởng họ (dòng họ A).
  - `TVB`: Thành viên đã xác minh thuộc dòng họ B.
  - `QTV`: Quản trị viên hệ thống.
  - `MOI`: Tài khoản chưa xác minh thuộc dòng họ nào.
- **Lưu ý `TODO / NEEDS CONFIRMATION`:** Các đường dẫn chi tiết (`/posts`, `/announcements`, `/content-reports`, `/notifications`, `/media`) và thông số SSE (vé 60s, heartbeat 25s) sẽ được đối chiếu lại với bản SRS chính thức và chốt trong `community-events.yaml`.

## Danh sách Test Case (12 case)

| Mã TC | Mã FR | Module | Kịch bản kiểm thử | Tiền điều kiện | Các bước thực hiện | Dữ liệu kiểm thử | Kết quả mong đợi | Ưu tiên | Loại kiểm thử |
|---|---|---|---|---|---|---|---|---|---|
| TC-COM-01 | FR-65, FR-68 | Community | Đăng bài chọn đối tượng xem theo chi và kiểm tra quyền hiển thị | `TV1` (chi 1 họ A), `TV2` (chi 2 họ A), `TVB` (họ B) đã đăng nhập | 1. `TV1` tạo bài chọn đối tượng xem là Chi 1.<br>2. `TV1` xem bảng tin.<br>3. `TV2` xem bảng tin.<br>4. `TVB` gọi `GET /api/v1/posts/{id}`. | `content`: "Họp chi 1 cuối tuần", `audience`: `BRANCH`, `branchId`: chi 1 | Tạo bài trả `201`. `TV1` thấy bài viết. `TV2` không thấy bài của chi 1 (nếu SRS quy định tách theo chi). `TVB` nhận `403 PERM_001` (SRS-06). | Cao | Functional / Security |
| TC-COM-02 | FR-65 | Community | Từ chối đăng bài nội dung rỗng và tài khoản chưa xác minh | `TV1` và `MOI` đã đăng nhập | 1. `TV1` gửi bài với `content` rỗng.<br>2. `MOI` gửi bài với nội dung hợp lệ. | `content`: `"   "` (lần 1), `"Xin chào"` (lần 2) | Lần 1: `400 VALID_001`, `details` báo lỗi ở trường `content`. Lần 2: `403 PERM_002`. Không tạo bản ghi trong DB. | Trung bình | Validation / Auth |
| TC-COM-03 | FR-66, FR-72 | Community | Bình luận bài viết và phát sinh thông báo cho tác giả | Có bài viết `P1` của `TV1` | 1. `TV2` (hoặc `TH`) bình luận vào `P1`.<br>2. Kiểm tra danh sách bình luận của `P1`.<br>3. `TV1` mở danh sách thông báo. | `content`: "Nhất trí tham gia!" | Tạo bình luận trả `201`. `P1` hiện bình luận mới đúng tác giả & thời gian UTC. `TV1` nhận 1 thông báo mới chưa đọc. | Cao | Functional / Integration |
| TC-COM-04 | FR-67 | Community | Bày tỏ cảm xúc và chuyển đổi/bỏ cảm xúc không bị trùng lặp | Có bài viết `P1` của `TV1`, `TV2` đã đăng nhập | 1. `TV2` thả cảm xúc `LIKE` vào `P1`.<br>2. `TV2` gửi lại cùng thao tác / đổi loại cảm xúc (nếu hỗ trợ).<br>3. Tải lại bài viết `P1`. | `reactionType`: `LIKE` (lần 1), lặp lại lần 2 | Chỉ tồn tại tối đa 1 bản ghi reaction hiệu lực cho cặp (`P1`, `TV2`). Số lượng cảm xúc cập nhật chính xác, không nhân đôi. | Trung bình | Functional |
| TC-COM-05 | FR-69, FR-70 | Community | Trưởng họ đăng thông báo dòng họ và ghim lên đầu | `TH` và `TV1` đã đăng nhập | 1. `TV1` thử gọi API đăng thông báo dòng họ.<br>2. `TH` đăng thông báo và chọn ghim.<br>3. `TV1` mở `announcements.html`. | `title`: "Thông báo họp họ Xuân 2027", `isPinned`: `true` | Lần 1: `403 PERM_001`. Lần 2: `201`. Lần 3: thông báo đã ghim hiển thị ở vị trí đầu danh sách cho `TV1`. | Cao | Functional / Auth |
| TC-COM-06 | FR-71, FR-72 | Notification | Xem danh sách thông báo phân trang và đánh dấu đã đọc | `TV1` có ít nhất 2 thông báo chưa đọc, `TVB` thuộc họ B | 1. `TV1` gọi `GET /api/v1/notifications?page=0&size=20`.<br>2. `TV1` đánh dấu đã đọc 1 thông báo.<br>3. `TVB` thử đánh dấu đã đọc thông báo của `TV1`. | `page=0, size=20` | Lần 1: `200`, đúng cấu trúc phân trang phẳng (`page`, `size`, `totalElements`, `totalPages`). Lần 2: `200`, `isRead=true`, số chưa đọc giảm 1. Lần 3: `403 PERM_001` (hoặc `404` nếu không tồn tại). | Cao | Functional / Security |
| TC-COM-07 | FR-73 | Realtime (SSE) | Xin vé SSE hạn 60 giây, mở luồng và nhận thông báo tức thời (< 2s) | `TV1` đang mở `feed.html` (kết nối SSE thành công) | 1. Quan sát request xin vé kết nối.<br>2. Quan sát URL mở `EventSource`.<br>3. `TH` tạo thông báo dòng họ mới. | Vé hợp lệ (TTL 60s), `ticket` chỉ dùng 1 lần | Vé trả `201` (không chứa JWT trên query string `EventSource`). Sau khi `TH` commit, trình duyệt `TV1` nhận sự kiện SSE và cập nhật chuông thông báo trong vòng **< 2 giây** không cần reload trang. Dùng lại vé cũ trả `401 AUTH_002`. | Cao | Realtime / Security |
| TC-COM-08 | FR-74 | Realtime (SSE) | Tự kết nối lại (< 5s), giữ kết nối heartbeat và nhận bù qua `lastEventId` | `TV1` đã kết nối SSE, lưu `lastEventId` của thông báo gần nhất | 1. Chờ > 25 giây khi không có sự kiện.<br>2. Ngắt mạng trình duyệt `TV1`.<br>3. Khi mất mạng, tạo 2 thông báo mới cho `TV1`.<br>4. Bật lại mạng. | `lastEventId`: ID sự kiện cuối trước khi rớt mạng | Sau 25s kết nối vẫn sống nhờ heartbeat. Sau khi có mạng lại, client xin vé mới và reconnect trong **< 5 giây**, nhận bù đầy đủ 2 thông báo bị lỡ đúng thứ tự. | Cao | Realtime / Reliability |
| TC-COM-09 | FR-65, NFR-20 | Media Upload | Tải ảnh hợp lệ, từ chối tệp quá dung lượng và tệp giả mạo định dạng | `TV1` đã đăng nhập; chuẩn bị 3 tệp: ảnh PNG 2 MB, ảnh PNG 6 MB, tệp thực thi/text đổi đuôi `.jpg` | 1. Tải ảnh PNG 2 MB.<br>2. Tải ảnh PNG 6 MB.<br>3. Tải tệp đổi đuôi `.jpg` (magic bytes sai). | 2 MB PNG (hợp lệ), 6 MB PNG (> 5 MB), `fake.jpg` | Tệp 1: `201`, lưu bằng tên UUID ngoài webroot, trả `url` dạng `/api/v1/media/{id}` (không lộ đường dẫn đĩa). Tệp 2: `413 FILE_001`. Tệp 3: `415 FILE_002`. (TODO xác nhận mã lỗi theo SRS). | Cao | Security / Upload |
| TC-COM-10 | FR-75 | Moderation | Thành viên báo cáo nội dung vi phạm và chặn báo cáo trùng | Có bài viết `P1`, `TV2` đã đăng nhập | 1. `TV2` gửi báo cáo vi phạm cho `P1` kèm lý do.<br>2. `TV2` gửi lại báo cáo thứ 2 cho cùng `P1`.<br>3. `TVB` (họ B) thử báo cáo `P1`. | `targetType`: `POST`, `targetId`: `P1`, `reason`: "Nội dung không phù hợp" | Lần 1: `201`, trạng thái `PENDING`. Lần 2: `409 CONFLICT_001` (nếu cấm trùng theo SRS – TODO xác nhận). Lần 3: `403 PERM_001`. | Cao | Functional / Security |
| TC-COM-11 | FR-76, FR-77, FR-85 | Moderation | Trưởng họ / QTV ẩn nội dung vi phạm và ghi nhật ký kiểm toán | Có báo cáo `R1` trạng thái `PENDING` gắn bài `P1` | 1. `TV1` (thành viên thường) gọi API xử lý `R1`.<br>2. `TH` (hoặc `QTV`) chọn "Ẩn nội dung" cho `R1`.<br>3. `TV2` tải lại bảng tin.<br>4. `QTV` kiểm tra `audit_log`. | Quyết định: `HIDDEN`, ghi chú xử lý | Lần 1: `403 PERM_001`. Lần 2: `200`, `R1.status = HIDDEN`. Lần 3: `P1` không còn hiện với thành viên thường. Lần 4: có dòng `audit_log` ghi nhận người xử lý và thời gian. | Cao | Functional / Audit |
| TC-COM-12 | FR-76, FR-77, FR-85 | Moderation | Bỏ qua báo cáo (DISMISSED) giữ nguyên nội dung gốc | Có báo cáo `R2` trạng thái `PENDING` gắn bài `P2` | 1. `TH` (hoặc `TC` đúng phạm vi chi) mở hàng đợi kiểm duyệt.<br>2. Chọn "Bỏ qua" cho `R2`.<br>3. `TV1` xem lại bảng tin. | Quyết định: `DISMISSED`, ghi chú: "Không vi phạm" | Trả `200`, `R2.status = DISMISSED`. Bài viết `P2` vẫn hiển thị bình thường trên bảng tin. `audit_log` có bản ghi thao tác. | Trung bình | Functional |

## Bảng truy vết phần Người 6

| Mã FR | Test case | Ghi chú |
|---|---|---|
| FR-65 | TC-COM-01, TC-COM-02, TC-COM-09 | Đăng bài, lọc quyền xem, đính kèm ảnh |
| FR-66 | TC-COM-03 | Bình luận |
| FR-67 | TC-COM-04 | Cảm xúc |
| FR-68 | TC-COM-01 | Lọc bảng tin theo đối tượng xem |
| FR-69 | TC-COM-05 | Đăng thông báo dòng họ |
| FR-70 | TC-COM-05 | Ghim thông báo dòng họ |
| FR-71 | TC-COM-06 | Xem danh sách thông báo |
| FR-72 | TC-COM-03, TC-COM-06 | Đánh dấu đã đọc / sinh thông báo |
| FR-73 | TC-COM-07 | SSE real-time < 2s |
| FR-74 | TC-COM-08 | Reconnect < 5s, heartbeat 25s, `lastEventId` |
| FR-75 | TC-COM-10 | Báo cáo vi phạm |
| FR-76 | TC-COM-11, TC-COM-12 | Xem & xử lý báo cáo |
| FR-77 | TC-COM-11, TC-COM-12 | Ẩn / bỏ qua nội dung |
| FR-85 | TC-COM-11, TC-COM-12 | Kiểm duyệt phía quản trị |

# Danh sách Test Case Tuần 2 (Sprint 2)

- **Người tổng hợp & thực hiện:** Sơn (QA Lead)
- **Nguồn lọc:** [test-cases.xlsx](test-cases.xlsx) (97 ca cho 88 FR trên `main`, tag `docs-w1`) và tiêu chí nghiệm thu trong bảng phân công Tuần 2.
- **Phạm vi FR Tuần 2 (24 FR):**
  - Tường: `FR-01` – `FR-04`, `FR-08`, `FR-78`, `FR-88`
  - Quân: `FR-16` – `FR-19`
  - Minh Hiếu: `FR-22` – `FR-26`, `FR-44`
  - Khôi: `FR-32`, `FR-33`
  - Thùy Dương: `FR-54`, `FR-59`
  - Sơn: `FR-65`, `FR-68`, `FR-71`, bảo mật tải tệp (`NFR-20`)
- **Mốc & môi trường kiểm thử:** Thứ 5, 31/12/2026 trên nhánh `main` commit `dfb1095` (sau khi gộp đủ PR #71 và PR #72), chạy bằng `docker compose down -v && docker compose up -d --build` (Nginx `http://localhost`, MySQL 8.4 cổng `3307`, Spring Boot 3.3, trình duyệt Chromium).
- **Tổng hợp kết quả:** **35/35 ca Đạt (0 Lỗi, 0 Chưa chạy)**; luồng tích hợp 6 bước Đạt 6/6; Swagger UI tại `http://localhost/swagger/` tải đủ 4 tệp OpenAPI không lỗi.

---

## 1. Các test case lọc từ `test-cases.xlsx` (29 ca – phủ 24/24 FR tuần 2)

| Mã TC | Mã FR | Module | Kịch bản kiểm thử | Phụ trách | Kết quả | Ngày chạy | Commit `main` | Ghi chú kiểm thử thực tế |
|---|---|---|---|---|---|---|---|---|
| TC-AUTH-01 | FR-01 | Auth / Admin | Đăng ký hợp lệ (email chuẩn hóa chữ thường, đủ 16 tuổi) | Tường | Đạt | 31/12/2026 | `dfb1095` | API `201`, chuẩn hóa email chữ thường; UI `register.html` tạo tài khoản và chuyển về `login.html`. |
| TC-AUTH-02 | FR-01 | Auth / Admin | Đăng ký trùng email khác chữ hoa (`409 CONFLICT_001`) | Tường | Đạt | 31/12/2026 | `dfb1095` | API trả `409 CONFLICT_001`. |
| TC-AUTH-03 | FR-01 | Auth / Admin | Kiểm tra biên tuổi đăng ký (15 tuổi từ chối, đủ 16 tuổi chấp nhận) | Tường | Đạt | 31/12/2026 | `dfb1095` | 15 tuổi trả `400`; đủ 16 tuổi trả `201`. |
| TC-AUTH-04 | FR-01 | Auth / Admin | Kiểm tra biên độ dài mật khẩu (7, 8, 72, 73 ký tự / 72 byte UTF-8) | Tường | Đạt | 31/12/2026 | `dfb1095` | 7 ký tự: `400`; 8 và 72 byte: `201`; 73 ký tự và 37×`á` (74 byte UTF-8): `400`. |
| TC-AUTH-05 | FR-02 | Auth / Admin | Đăng nhập thành công, nhận access token 15p & refresh token 7 ngày | Tường | Đạt | 31/12/2026 | `dfb1095` | API trả `200` kèm `accessToken` và `refreshToken`; UI `login.html` đăng nhập thành công. |
| TC-AUTH-06 | FR-02 | Auth / Admin | Sai mật khẩu và sai email trả cùng thông báo `401 AUTH_001` | Tường | Đạt | 31/12/2026 | `dfb1095` | Cả hai trường hợp trả `401` cùng thông báo `"Email hoặc mật khẩu không đúng"`. |
| TC-AUTH-08 | FR-03 | Auth / Admin | Xoay vòng refresh token; dùng lại token cũ trả `401 AUTH_002` | Tường | Đạt | 31/12/2026 | `dfb1095` | Làm mới trả `200`, gửi lại token cũ bị chặn `401 AUTH_002`. |
| TC-AUTH-09 | FR-04 | Auth / Admin | Đăng xuất thu hồi phiên hiện tại, không làm mới được nữa | Tường | Đạt | 31/12/2026 | `dfb1095` | API `200` và chặn làm mới `401 AUTH_002`; UI đăng xuất hoạt động ở cả trang trong dòng họ và `join-family.html` (PR #72). |
| TC-AUTH-10 | FR-08 | Auth / Admin | Gọi API thiếu token / token sai / token hết hạn trả `401 AUTH_002` | Tường | Đạt | 31/12/2026 | `dfb1095` | Thiếu token và token sai đều trả `401 AUTH_002`. |
| TC-AUTH-24 | FR-78 | Auth / Admin | Nhật ký kiểm toán chỉ thêm, không sửa/xóa được | Tường | Đạt | 31/12/2026 | `dfb1095` | Bảng `audit_log` ghi nhận đủ thao tác (82 dòng sau các lượt kiểm thử), schema không có `updated_at`/`deleted_at`. |
| TC-AUTH-27 | FR-88 | Auth / Admin | Khởi tạo Quản trị viên đầu tiên từ `.env` (không tạo trùng) | Tường | Đạt | 31/12/2026 | `dfb1095` | Khởi tạo đúng 1 tài khoản `SYSTEM_ADMIN` từ `.env`, đăng nhập `200`. |
| TC-AUTH-28 | FR-88 | Auth / Admin | Không có mật khẩu mặc định trong mã nguồn và migration | Tường | Đạt | 31/12/2026 | `dfb1095` | Quét `backend/src/main` và `db/migration` không phát hiện mật khẩu quản trị mặc định. |
| TC-FAM-13 | FR-16 | Family | Tạo dòng họ mới → người tạo thành Trưởng họ (`BRANCH_ADMIN`, không gán chi) | Quân | Đạt | 31/12/2026 | `dfb1095` | API `201` (`role=BRANCH_ADMIN`, `familyHead=true`, `branchId=null`); UI `join-family.html` có thanh trên (PR #72), tạo họ xong chuyển sang `family.html`. |
| TC-FAM-14 | FR-17 | Family | Sửa, xóa dòng họ (chặn xóa khi còn thành viên) | Quân | Đạt | 31/12/2026 | `dfb1095` | `PATCH` `200`; xóa họ còn thành viên `409 CONFLICT_001`; xóa họ rỗng `200`. |
| TC-FAM-15 | FR-18 | Family | Quản lý chi họ nhiều cấp, chặn vòng lặp chi cha – chi con | Quân | Đạt | 31/12/2026 | `dfb1095` | Tạo chi nhiều cấp `201`, đặt vòng lặp cha–con bị chặn `409 CONFLICT_001`; UI `family.html` tạo và hiển thị chi đúng. |
| TC-FAM-16 | FR-19 | Family | Mã dòng họ, mã chi và nút sao chép mã | Quân | Đạt | 31/12/2026 | `dfb1095` | API trả đủ UUID; UI `family.html` hiển thị mã dòng họ, mã chi cùng nút "Sao chép mã" và "Sao chép đường dẫn mời". |
| TC-H-01 | FR-22, FR-23 | Genealogy | Thêm thành viên (người sống bắt buộc ngày sinh, tổ tiên chỉ cần năm sinh) | Minh Hiếu | Đạt | 31/12/2026 | `dfb1095` | API chặn người sống thiếu ngày sinh (`400`), nhận người sống đủ ngày sinh (`201`) và tổ tiên chỉ năm sinh (`201`); UI `persons.html` thêm được cả hai. |
| TC-H-02 | FR-24–26, FR-44 | Genealogy | Tìm không dấu (`dang an`), lọc, xem hồ sơ chi tiết (FR-25), xóa bị chặn khi còn quan hệ, che thông tin trẻ <16 | Minh Hiếu | Đạt | 31/12/2026 | `dfb1095` | API & UI `persons.html`/`person.html`: tìm `dang an` ra `Đặng An`, xem hồ sơ đủ ngày sinh âm/dương, chặn xóa có quan hệ (`409 CONFLICT_001`), che trẻ <16 (`Nguyễn Thị Đức` sinh 2014 ẩn nút "Xem" với `MEMBER`). |
| TC-TREE-01 | FR-32 | Tree | Hiển thị cây gia phả 3 đời từ dữ liệu mẫu, tách dòng họ theo `family_id` | Khôi | Đạt | 31/12/2026 | `dfb1095` | API `/families/{id}/tree?depth=3` trả 25 nút `Họ Nguyễn (mẫu)`, chặn khác họ `403 PERM_001`; UI `tree.html` vẽ cây 3 đời thật từ API, không lẫn `Họ Trần`. |
| TC-TREE-02 | FR-33 | Tree | Phóng to, thu nhỏ, kéo, "Vừa màn hình", "Về gốc", cảm ứng hai ngón tay | Khôi | Đạt | 31/12/2026 | `dfb1095` | UI `tree.html` thử nút phóng to (`120%`), thu nhỏ (`100%`), "Vừa màn hình" (`23%`), "Về gốc" (`100%`) và kéo trên desktop đều đúng; cử chỉ hai ngón có xử lý trong `viewport.js` (chưa thử trên màn hình cảm ứng thật). |
| TC-EVT-01 | FR-54 | Events | Tạo sự kiện hợp lệ, trả đủ schema `Event` kèm ngày âm | Thùy Dương | Đạt | 31/12/2026 | `dfb1095` | API `201` trả `lunarDate` (`15/1/2027 Đinh Mùi`); UI `events.html` hiển thị sự kiện kèm ngày âm lịch. |
| TC-EVT-02 | FR-54 | Events | Từ chối thời gian kết thúc trước bắt đầu (`400 VALID_001`) | Thùy Dương | Đạt | 31/12/2026 | `dfb1095` | API trả `400 VALID_001`; UI `events.html` hiện lỗi `"Thời gian kết thúc phải sau thời gian bắt đầu"`. |
| TC-EVT-04 | FR-54 | Events | Chặn xem sự kiện dòng họ khác (`403 PERM_001`) | Thùy Dương | Đạt | 31/12/2026 | `dfb1095` | API trả `403 PERM_001`. |
| TC-CAL-06 | FR-59 | Calendar | Quy đổi dương – âm lịch Việt Nam UTC+7 (Tết Ất Sửu 21/01/1985, Tết Bính Ngọ 17/02/2026) | Thùy Dương | Đạt | 31/12/2026 | `dfb1095` | API `/calendar/convert` trả đúng `1/1/1985 Ất Sửu` và `1/1/2026 Bính Ngọ` (giao diện `calendar.html` thuộc Tuần 3). |
| TC-COM-01 | FR-65, FR-66 | Community | Đăng bài và kiểm tra cách ly dòng họ (`403 PERM_001`) | Sơn | Đạt | 31/12/2026 | `dfb1095` | API `201`, xem bài họ khác trả `403 PERM_001`; UI `feed.html` đăng và hiển thị bài đúng, đã có thẻ `noindex`. |
| TC-COM-02 | FR-65 | Community | Từ chối bài rỗng (`400 VALID_001`), bài `NEWS` sai quyền (`403 PERM_001`), chưa xác minh (`403 PERM_002`) | Sơn | Đạt | 31/12/2026 | `dfb1095` | API trả đúng cả 3 mã lỗi: rỗng `400 VALID_001`, `NEWS` bởi `MEMBER` `403 PERM_001`, chưa vào họ `403 PERM_002`. |
| TC-COM-04 | FR-68 | Community | Thả 4 cảm xúc (`LIKE`, `LOVE`, `HAHA`, `SAD`), đổi hoặc bỏ không trùng bản ghi | Sơn | Đạt | 31/12/2026 | `dfb1095` | API thả đủ 4 loại và 8 yêu cầu đồng thời đều `200`, chỉ 1 bản ghi hoạt động; UI `feed.html` chuyển `LIKE` → `LOVE` đúng. |
| TC-COM-06 | FR-71 | Notification | Xem thông báo phân trang, số chưa đọc trên chuông, đánh dấu đã đọc | Sơn | Đạt | 31/12/2026 | `dfb1095` | API (`3 → 2 → 0`) và UI `notifications.html` (có `noindex`) đều Đạt; sau PR #71 (`098df44`), số chưa đọc trên chuông hiển thị nhất quán trên mọi trang trong dòng họ (`dashboard`, `family`, `tree`, `persons`, `events`, `feed`, `notifications`), không gọi API ở `renderPublicLayout()` (`index.html`, `500.html`). |
| TC-COM-09 | FR-65, NFR-20 | Media Upload | Tải ảnh hợp lệ, từ chối >5 MB (`413 FILE_001`) và tệp giả mạo định dạng (`415 FILE_002`) | Sơn | Đạt | 31/12/2026 | `dfb1095` | API: PNG hợp lệ `201`, ảnh >5 MB `413 FILE_001`, ảnh giả mạo `415 FILE_002`; UI `feed.html` hiển thị ảnh qua `blob:` bình thường. |

---

## 2. Ca kiểm thử bổ sung theo tiêu chí nghiệm thu Tuần 2 (6 ca)

| Mã TC | Mã FR / NFR | Module | Kịch bản kiểm thử | Các bước thực hiện | Dữ liệu | Kết quả mong đợi | Ưu tiên | Kết quả (Ngày · Commit) |
|---|---|---|---|---|---|---|---|---|
| TC-W2-01 | FR-65, NFR-18 | Community (XSS) | Chặn XSS khi đăng bài chứa thẻ `<script>` | 1. Đăng nhập Thành viên.<br>2. Mở `feed.html`, đăng bài có nội dung chứa `<script>`.<br>3. Tải lại trang. | `<script>alert(1)</script>` | Hiển thị nguyên văn chuỗi `<script>alert(1)</script>` bằng `textContent`; **không** hiện hộp thoại `alert`, không thực thi mã. | Cao | **Đạt** (31/12/2026 · `dfb1095`) – Tải lại `feed.html` không bật `alert`, hiển thị nguyên văn chuỗi. |
| TC-W2-02 | NFR-17, NFR-20 | Media Upload (IDOR) | Chặn xem ảnh khi chưa đăng nhập hoặc khác dòng họ | 1. Thành viên họ A tải ảnh, lấy URL `/api/v1/media/{id}/content`.<br>2. Gọi URL đó không gửi token.<br>3. Gọi URL đó bằng token họ B. | URL ảnh vừa tải của họ A | Bước 2 trả `401 AUTH_002`. Bước 3 trả `403 PERM_001`. Không truy cập thẳng được thư mục `uploads`. | Cao | **Đạt** (31/12/2026 · `dfb1095`) – Chủ sở hữu `200`; thiếu token `401 AUTH_002`; khác họ `403 PERM_001`; `/uploads/` trả `404`. |
| TC-W2-03 | NFR-20 | Media Upload (PDF & EXE) | Kiểm tra tệp `.exe` đổi đuôi `.jpg` và PDF quá 10 MB | 1. Đổi đuôi tệp thực thi (`MZ...`) thành `fake.jpg`, gọi `POST /api/v1/media`.<br>2. Tải tệp PDF thật 11 MB. | `fake.jpg` (header `MZ`), `doc-11mb.pdf` | Bước 1 trả `415 FILE_002`. Bước 2 trả `413 FILE_001`. Không ghi tệp rác lên volume `uploads`. | Cao | **Đạt** (31/12/2026 · `dfb1095`) – `fake.jpg` trả `415 FILE_002`; PDF 11 MB trả `413 FILE_001`; số tệp trong `/app/uploads` không tăng (`3 → 3`). |
| TC-W2-04 | FR-68 | Community (Reaction) | Bấm hai lần cùng một cảm xúc thì bỏ cảm xúc | 1. Thành viên bấm `LIKE` trên bài viết `P1`.<br>2. Bấm lại `LIKE` lần thứ hai.<br>3. Kiểm tra bảng `reaction` và phản hồi API. | `postId = P1`, `reactionType = LIKE` | Lần 1 lưu 1 bản ghi (`LIKE`). Lần 2 gỡ cảm xúc (xóa mềm `deleted_at != null`), tổng lượt cảm xúc giảm 1, không tạo bản ghi trùng nhờ `active_key`. | Cao | **Đạt** (31/12/2026 · `dfb1095`) – API `DELETE` `200` (`active=0`, `softDeleted=1`); UI bấm `Thích` lần 2 giảm `1 → 0`, bỏ `is-selected`. |
| TC-W2-05 | FR-71 | Notification | Đánh dấu tất cả thông báo đã đọc và cập nhật chuông | 1. Thành viên có ≥ 3 thông báo chưa đọc mở `notifications.html`.<br>2. Bấm "Đánh dấu tất cả đã đọc".<br>3. Tải lại trang. | Tài khoản có 3 thông báo `is_read = false` | `PATCH /api/v1/notifications/read-all` trả `200`. Toàn bộ dòng chuyển trạng thái đã đọc; số chưa đọc trên chuông thanh điều hướng ẩn đi. | Trung bình | **Đạt** (31/12/2026 · `dfb1095`) – API `200` (`unreadCount=0`); UI chuyển toàn bộ sang "Đã đọc", ẩn badge chuông, giữ nguyên sau khi tải lại trang. |
| TC-W2-06 | NFR-53, NFR-54 | DevOps / DB | Chạy một lệnh `docker compose up -d --build` trên volume trống | 1. Chạy `docker compose down -v`.<br>2. Chạy `docker compose up -d --build`.<br>3. Kiểm tra 28 bảng Flyway (V1–V5), dữ liệu mẫu và cổng MySQL `3307`. | `.env` hợp lệ trên máy sạch | Toàn bộ dịch vụ `mysql`, `backend`, `nginx` khỏe mạnh trong ≤ 5 phút; tạo đủ 28 bảng không lỗi checksum; website mở được tại `http://localhost`. | Cao | **Đạt** (31/12/2026 · `dfb1095`) – Cả 3 dịch vụ `healthy` trong ~60 giây, tạo đủ 28 bảng (6 migration Flyway), cổng `3307` và `http://localhost` mở bình thường. |

---

## 3. Luồng tích hợp cuối Tuần 2 (Thứ 5, 31/12/2026 · commit `dfb1095`)

Kiểm thử xuyên suốt 6 bước trên `http://localhost`:

| Bước | Kịch bản | Kết quả | Chi tiết thực tế |
|---|---|---|---|
| 1 | Đăng ký tài khoản mới (`register.html`) → Đăng nhập (`login.html`) | Đạt | Đăng ký `qa.ui.w2.final@example.com`, chuyển về `login.html` có điền sẵn email, đăng nhập thành công (`200`). |
| 2 | Tạo dòng họ mới (`join-family.html`) → Trở thành Trưởng họ (`family.html`) | Đạt | `join-family.html` có thanh trên và nút Đăng xuất hoạt động (PR #72); tạo `Dòng họ QA Tuần 2` chuyển sang `family.html` với quyền Trưởng họ, hiện mã dòng họ, nút sao chép mã và tạo được `Chi Một QA`. |
| 3 | Thêm thành viên & hồ sơ (`persons.html`) → Tìm không dấu | Đạt | Thêm `Đặng An` (còn sống, `1990-08-20`) và `Cụ Tổ QA` (đã mất, năm sinh `1890`); tìm `dang an` lọc đúng `Đặng An`, mở `person.html` đủ ngày sinh âm/dương. |
| 4 | Xem cây gia phả 3 đời (`tree.html`), phóng to, kéo | Đạt | Đăng nhập thành viên `Họ Nguyễn (mẫu)` xem cây 3 đời thật từ API (25 nút, không lẫn `Họ Trần`); phóng to (`120%`), thu nhỏ (`100%`), "Vừa màn hình" (`23%`), "Về gốc" (`100%`) chạy mượt. |
| 5 | Đăng bài kèm ảnh trên bảng tin (`feed.html`), thả/bỏ cảm xúc, kiểm tra XSS `<script>alert(1)</script>` | Đạt | Đăng bài XSS tải lại không chạy script; thả và bấm lại để bỏ `Thích`, chuyển sang `Yêu thích`; bài viết kèm ảnh PNG hiển thị bình thường qua `blob:`. |
| 6 | Kiểm tra chuông thông báo và danh sách thông báo (`notifications.html`), đánh dấu đã đọc | Đạt | Sau PR #71 (`098df44`), badge số chưa đọc trên chuông hiển thị nhất quán trên mọi trang trong dòng họ (`dashboard`, `family`, `tree`, `persons`, `events`, `feed`, `notifications`); bấm "Đánh dấu tất cả đã đọc" về `0` và giữ nguyên sau tải lại. |

*(Kiểm tra thêm: `events.html` tạo sự kiện hợp lệ kèm ngày âm lịch `15/1 Đinh Mùi` và chặn `endAt < startAt` đều Đạt; `http://localhost/swagger/` tải đủ giao diện Swagger UI; `index.html` và `500.html` không gọi API đếm thông báo.)*

---

## 4. Ghi nhận cải thiện cho Tuần 3 (không chặn nghiệm thu Tuần 2)

Không có lỗi chặn nghiệm thu ở phạm vi Tuần 2 (35/35 ca Đạt). Hai điểm nhỏ nên theo dõi bằng GitHub Issues trong Tuần 3:

| Mức độ | Khu vực | Mô tả thực tế | Đề xuất xử lý |
|---|---|---|---|
| **Thấp** | Giao diện / `layout.js` | 5 liên kết trên thanh điều hướng bên (`calendar.html`, `relationship.html`, `directory.html`, `heritage.html`, `statistics.html`) hiện là tệp HTML rỗng `0 byte` (chức năng Tuần 3–4), bấm vào hiện màn hình trắng (`HTTP 200`, mất thanh điều hướng quay lại). | Hoàn thiện dần trong Tuần 3–4 hoặc đặt trang giữ chỗ tối thiểu dùng `initMemberLayout()` có thông báo đang xây dựng. |
| **Thấp** | Hạ tầng / `docker/nginx/default.conf` | Nginx chưa đặt `Cache-Control: no-cache` cho tệp tĩnh `.html`, `.js`, `.css` nên khi cập nhật giao diện mới, trình duyệt có thể tiếp tục dùng bản JS/HTML lưu tạm cũ cho đến khi người dùng bấm `Ctrl+Shift+R`. | Bổ sung `add_header Cache-Control "no-cache";` (vẫn giữ `ETag` để trả `304 Not Modified`) cho các tệp `.html`, `.js`, `.css` trong cấu hình Nginx. |

---

## 5. Các ca chuyển sang danh sách Tuần 3, Tuần 4 (chưa có chức năng ở Tuần 2)

| Mã TC | Kịch bản / Chức năng phụ thuộc | Tuần thực hiện |
|---|---|---|
| TC-AUTH-16 | Trưởng họ xin mã đặt lại mật khẩu cho tài khoản của dòng họ khác (`FR-07`) | Tuần 3 |
| TC-AUTH-22 | Quản lý người dùng (`FR-84`) | Tuần 3 |
| TC-AUTH-23 | Xem và lọc nhật ký kiểm toán (`FR-79`) | Tuần 4 |
| TC-H-06 | Đánh dấu đã mất (`FR-29`) | Tuần 3 |
| TC-H-08 | Hồ sơ nghề nghiệp và học vấn (`FR-46`, `FR-47`; riêng `FR-25` đã có `TC-H-02`) | Tuần 3 |

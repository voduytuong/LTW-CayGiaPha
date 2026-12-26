# Danh sách Test Case Tuần 2 (Sprint 2)

- **Người tổng hợp:** Sơn (QA Lead)
- **Nguồn lọc:** [test-cases.xlsx](test-cases.xlsx) (97 ca cho 88 FR trên `main`, tag `docs-w1`) và tiêu chí nghiệm thu trong bảng phân công Tuần 2.
- **Phạm vi FR Tuần 2 (24 FR):**
  - Tường: `FR-01` – `FR-04`, `FR-08`, `FR-78`, `FR-88`
  - Quân: `FR-16` – `FR-19`
  - Minh Hiếu: `FR-22` – `FR-26`, `FR-44`
  - Khôi: `FR-32`, `FR-33`
  - Thùy Dương: `FR-54`, `FR-59`
  - Sơn: `FR-65`, `FR-68`, `FR-71`, bảo mật tải tệp (`NFR-20`)
- **Mốc chạy kiểm thử:** Chủ nhật 03/01/2027 (sau khi nối API thật và chạy `docker compose up -d --build`).

---

## 1. Các test case lọc từ `test-cases.xlsx` (34 ca – phủ 24/24 FR tuần 2)

| Mã TC | Mã FR | Module | Kịch bản kiểm thử | Phụ trách | Kết quả |
|---|---|---|---|---|---|
| TC-AUTH-01 | FR-01 | Auth / Admin | Đăng ký hợp lệ (email chuẩn hóa chữ thường, đủ 16 tuổi) | Tường | Chưa chạy |
| TC-AUTH-02 | FR-01 | Auth / Admin | Đăng ký trùng email khác chữ hoa (`409 CONFLICT_001`) | Tường | Chưa chạy |
| TC-AUTH-03 | FR-01 | Auth / Admin | Kiểm tra biên tuổi đăng ký (15 tuổi từ chối, đủ 16 tuổi chấp nhận) | Tường | Chưa chạy |
| TC-AUTH-04 | FR-01 | Auth / Admin | Kiểm tra biên độ dài mật khẩu (7, 8, 72, 73 ký tự) | Tường | Chưa chạy |
| TC-AUTH-05 | FR-02 | Auth / Admin | Đăng nhập thành công, nhận access token 15p & refresh token 7 ngày | Tường | Chưa chạy |
| TC-AUTH-06 | FR-02 | Auth / Admin | Sai mật khẩu và sai email trả cùng thông báo `401 AUTH_001` | Tường | Chưa chạy |
| TC-AUTH-08 | FR-03 | Auth / Admin | Xoay vòng refresh token; dùng lại token cũ trả `401 AUTH_002` | Tường | Chưa chạy |
| TC-AUTH-09 | FR-04 | Auth / Admin | Đăng xuất thu hồi phiên hiện tại, không làm mới được nữa | Tường | Chưa chạy |
| TC-AUTH-10 | FR-08 | Auth / Admin | Gọi API thiếu token / token sai / token hết hạn trả `401 AUTH_002` | Tường | Chưa chạy |
| TC-AUTH-16 | FR-07, FR-08 | Auth / Admin | Kiểm tra chéo dòng họ trả `403 PERM_001` (SRS-06) | Tường | Chưa chạy |
| TC-AUTH-22 | FR-08, FR-84 | Auth / Admin | Thành viên/Trưởng họ gọi trang/API quản trị trả `403 PERM_001` | Tường | Chưa chạy |
| TC-AUTH-23 | FR-78, FR-79 | Auth / Admin | Ghi nhật ký kiểm toán đầy đủ, không chứa mật khẩu hay token | Tường | Chưa chạy |
| TC-AUTH-24 | FR-78 | Auth / Admin | Nhật ký kiểm toán chỉ thêm, không sửa/xóa được | Tường | Chưa chạy |
| TC-AUTH-27 | FR-88 | Auth / Admin | Khởi tạo Quản trị viên đầu tiên từ `.env` (không tạo trùng) | Tường | Chưa chạy |
| TC-AUTH-28 | FR-88 | Auth / Admin | Không có mật khẩu mặc định trong mã nguồn và migration | Tường | Chưa chạy |
| TC-FAM-13 | FR-16 | Family | Tạo dòng họ mới → người tạo thành Trưởng họ (`BRANCH_ADMIN`, không gán chi) | Quân | Chưa chạy |
| TC-FAM-14 | FR-17 | Family | Sửa, xóa dòng họ (chặn xóa khi còn thành viên) | Quân | Chưa chạy |
| TC-FAM-15 | FR-18 | Family | Quản lý chi họ nhiều cấp, chặn vòng lặp chi cha – chi con | Quân | Chưa chạy |
| TC-FAM-16 | FR-19 | Family | Mã dòng họ, mã chi và nút sao chép mã | Quân | Chưa chạy |
| TC-H-01 | FR-22, FR-23 | Genealogy | Thêm thành viên (người sống bắt buộc ngày sinh, tổ tiên chỉ cần năm sinh) | Minh Hiếu | Chưa chạy |
| TC-H-02 | FR-24–26, FR-44 | Genealogy | Tìm không dấu (`dang an`), lọc, xóa bị chặn khi còn quan hệ, che thông tin trẻ <16 | Minh Hiếu | Chưa chạy |
| TC-H-06 | FR-23, FR-29 | Genealogy | Cập nhật hồ sơ và ghi nhật ký | Minh Hiếu | Chưa chạy |
| TC-H-08 | FR-25 | Genealogy | Hiển thị hồ sơ chi tiết theo quyền (NFR-25–27, SRS-26, SRS-27) | Minh Hiếu | Chưa chạy |
| TC-TREE-01 | FR-32 | Tree | Hiển thị cây gia phả 3 đời từ dữ liệu mẫu, tách dòng họ theo `family_id` | Khôi | Chưa chạy |
| TC-TREE-02 | FR-33 | Tree | Phóng to, thu nhỏ, kéo, "Vừa màn hình", "Về gốc", cảm ứng hai ngón tay | Khôi | Chưa chạy |
| TC-EVT-01 | FR-54 | Events | Tạo sự kiện hợp lệ, trả đủ schema `Event` kèm ngày âm | Thùy Dương | Chưa chạy |
| TC-EVT-02 | FR-54 | Events | Từ chối thời gian kết thúc trước bắt đầu (`400 VALID_001`) | Thùy Dương | Chưa chạy |
| TC-EVT-04 | FR-54 | Events | Chặn xem sự kiện dòng họ khác (`403 PERM_001`) | Thùy Dương | Chưa chạy |
| TC-CAL-06 | FR-59 | Calendar | Quy đổi dương – âm lịch Việt Nam UTC+7 (Tết Ất Sửu 21/01/1985, Tết Bính Ngọ 17/02/2026) | Thùy Dương | Chưa chạy |
| TC-COM-01 | FR-65, FR-66 | Community | Đăng bài và kiểm tra cách ly dòng họ (`403 PERM_001`) | Sơn | Chưa chạy |
| TC-COM-02 | FR-65 | Community | Từ chối bài rỗng (`400 VALID_001`), bài `NEWS` sai quyền (`403 PERM_001`), chưa xác minh (`403 PERM_002`) | Sơn | Chưa chạy |
| TC-COM-04 | FR-68 | Community | Thả 4 cảm xúc (`LIKE`, `LOVE`, `HAHA`, `SAD`), đổi hoặc bỏ không trùng bản ghi | Sơn | Chưa chạy |
| TC-COM-06 | FR-71 | Notification | Xem thông báo phân trang, số chưa đọc trên chuông, đánh dấu đã đọc | Sơn | Chưa chạy |
| TC-COM-09 | FR-65, NFR-20 | Media Upload | Tải ảnh hợp lệ, từ chối >5 MB (`413 FILE_001`) và tệp giả mạo định dạng (`415 FILE_002`) | Sơn | Chưa chạy |

---

## 2. Ca kiểm thử bổ sung theo tiêu chí nghiệm thu Tuần 2 (6 ca)

| Mã TC | Mã FR / NFR | Module | Kịch bản kiểm thử | Các bước thực hiện | Dữ liệu | Kết quả mong đợi | Ưu tiên |
|---|---|---|---|---|---|---|---|
| TC-W2-01 | FR-65, NFR-18 | Community (XSS) | Chặn XSS khi đăng bài chứa thẻ `<script>` | 1. Đăng nhập Thành viên.<br>2. Mở `feed.html`, đăng bài có nội dung chứa `<script>`.<br>3. Tải lại trang. | `<script>alert(1)</script>` | Hiển thị nguyên văn chuỗi `<script>alert(1)</script>` bằng `textContent`; **không** hiện hộp thoại `alert`, không thực thi mã. | Cao |
| TC-W2-02 | NFR-17, NFR-20 | Media Upload (IDOR) | Chặn xem ảnh khi chưa đăng nhập hoặc khác dòng họ | 1. Thành viên họ A tải ảnh, lấy URL `/api/v1/media/{id}/content`.<br>2. Gọi URL đó không gửi token.<br>3. Gọi URL đó bằng token họ B. | URL ảnh vừa tải của họ A | Bước 2 trả `401 AUTH_002`. Bước 3 trả `403 PERM_001`. Không truy cập thẳng được thư mục `uploads`. | Cao |
| TC-W2-03 | NFR-20 | Media Upload (PDF & EXE) | Kiểm tra tệp `.exe` đổi đuôi `.jpg` và PDF quá 10 MB | 1. Đổi đuôi tệp thực thi (`MZ...`) thành `fake.jpg`, gọi `POST /api/v1/media`.<br>2. Tải tệp PDF thật 11 MB. | `fake.jpg` (header `MZ`), `doc-11mb.pdf` | Bước 1 trả `415 FILE_002`. Bước 2 trả `413 FILE_001`. Không ghi tệp rác lên volume `uploads`. | Cao |
| TC-W2-04 | FR-68 | Community (Reaction) | Bấm hai lần cùng một cảm xúc thì bỏ cảm xúc | 1. Thành viên bấm `LIKE` trên bài viết `P1`.<br>2. Bấm lại `LIKE` lần thứ hai.<br>3. Kiểm tra bảng `reaction` và phản hồi API. | `postId = P1`, `reactionType = LIKE` | Lần 1 lưu 1 bản ghi (`LIKE`). Lần 2 gỡ cảm xúc (xóa mềm `deleted_at != null`), tổng lượt cảm xúc giảm 1, không tạo bản ghi trùng nhờ `active_key`. | Cao |
| TC-W2-05 | FR-71 | Notification | Đánh dấu tất cả thông báo đã đọc và cập nhật chuông | 1. Thành viên có ≥ 3 thông báo chưa đọc mở `notifications.html`.<br>2. Bấm "Đánh dấu tất cả đã đọc".<br>3. Tải lại trang. | Tài khoản có 3 thông báo `is_read = false` | `PATCH /api/v1/notifications/read-all` trả `200`. Toàn bộ dòng chuyển trạng thái đã đọc; số chưa đọc trên chuông thanh điều hướng về `0`. | Trung bình |
| TC-W2-06 | NFR-53, NFR-54 | DevOps / DB | Chạy một lệnh `docker compose up -d --build` trên volume trống | 1. Chạy `docker compose down -v`.<br>2. Chạy `docker compose up -d --build`.<br>3. Kiểm tra 28 bảng Flyway (V1–V5), dữ liệu mẫu và cổng MySQL `3307`. | `.env` hợp lệ trên máy sạch | Toàn bộ dịch vụ `mysql`, `backend`, `nginx` khỏe mạnh trong ≤ 5 phút; tạo đủ 28 bảng không lỗi checksum; website mở được tại `http://localhost`. | Cao |

---

## 3. Luồng tích hợp cuối Tuần 2 (Chủ nhật 03/01)

Kiểm thử xuyên suốt 6 bước trên `http://localhost`:
1. Đăng ký tài khoản mới (`register.html`) → Đăng nhập (`login.html`).
2. Tạo dòng họ mới (`join-family.html`) → Trở thành Trưởng họ.
3. Thêm thành viên & hồ sơ (`persons.html`) → Tìm không dấu.
4. Xem cây gia phả 3 đời (`tree.html`), phóng to, kéo.
5. Đăng bài kèm ảnh trên bảng tin (`feed.html`), thả/bỏ cảm xúc, kiểm tra XSS `<script>alert(1)</script>`.
6. Kiểm tra chuông thông báo và danh sách thông báo (`notifications.html`), đánh dấu đã đọc.

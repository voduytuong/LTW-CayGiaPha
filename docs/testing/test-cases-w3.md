# Danh sách Test Case Tuần 3 (Sprint 3)

- **Người tổng hợp:** Sơn (QA Lead)
- **Nguồn lọc:** [test-cases.xlsx](test-cases.xlsx), Tài liệu đặc tả yêu cầu (SRS bản 31/12/2026 kèm Phụ lục A) và tiêu chí nghiệm thu trong bảng phân công Tuần 3 (02/01 – 07/01/2027).
- **Phạm vi FR Tuần 3 (31 FR + 8 NFR trọng tâm):**
  - Tường: `FR-05` – `FR-07`, `FR-09`, `FR-84`, `NFR-19`
  - Quân: `FR-10` – `FR-15`
  - Minh Hiếu: `FR-27` – `FR-31`, `FR-46`, `FR-47`, `NFR-33`
  - Khôi: `FR-34` – `FR-37`, `NFR-04`
  - Thùy Dương: `FR-55`, `FR-60` – `FR-63`, `NFR-07`, `NFR-37`
  - Sơn: `FR-66`, `FR-67`, `FR-72` – `FR-74`, `NFR-06`, `NFR-11`, `NFR-23`, `NFR-36`
- **Mốc chạy kiểm thử chốt:** Thứ 5, 07/01/2027 trên cùng một commit `main` (mỗi ca ghi `Đạt` hoặc `Lỗi`, ngày chạy và mã commit `main`).

---

## 1. Các test case chức năng Tuần 3 (34 ca – phủ 31/31 FR tuần 3)

| Mã TC | Mã FR | Module | Kịch bản kiểm thử | Phụ trách | Kết quả | Ngày chạy | Commit `main` | Ghi chú |
|---|---|---|---|---|---|---|---|---|
| TC-AUTH-11 | FR-05 | Auth | Đổi mật khẩu đúng mật khẩu cũ; thu hồi mọi refresh token của các thiết bị khác | Tường | Chưa chạy | — | — | |
| TC-AUTH-12 | FR-06, NFR-19 | Auth | Đăng nhập sai 5 lần/phút theo cặp (IP, email) → lần thứ 6 trả `429 RATE_001` kèm `Retry-After` và ghi `LOGIN_BLOCKED` | Tường | Chưa chạy | — | — | |
| TC-AUTH-13 | FR-07 | Auth | Cấp mã đặt lại mật khẩu 8 ký tự (hạn 30 phút, BCrypt) và đặt lại mật khẩu thành công | Tường | Chưa chạy | — | — | |
| TC-AUTH-14 | FR-07, SRS-05 | Auth | Mã đặt lại sai, hết hạn, đã dùng hoặc sai 5 lần bị hủy đều trả `400 VALID_001` cùng một thông báo chung | Tường | Chưa chạy | — | — | |
| TC-AUTH-16 | FR-07 | Auth | Trưởng họ xin cấp mã đặt lại mật khẩu cho tài khoản thuộc dòng họ khác bị chặn (`403 PERM_001`) | Tường | Chưa chạy | — | — | |
| TC-AUTH-17 | FR-09 | Auth | Xem và cập nhật hồ sơ cá nhân (`profile.html`), giữ điều kiện đủ 16 tuổi, không đổi email | Tường | Chưa chạy | — | — | |
| TC-AUTH-22 | FR-84, SRS-08/17/18 | Admin | Quản lý người dùng (`admin/users.html`): khóa (có hiệu lực ngay `403 AUTH_003`), mở khóa, bổ nhiệm Trưởng họ (chuyển Trưởng họ cũ về `MEMBER`), chặn cấp `SYSTEM_ADMIN` cho người thuộc dòng họ (`409 CONFLICT_001`), chặn tự khóa | Tường | Chưa chạy | — | — | |
| TC-JOIN-01 | FR-10, FR-12, SRS-14 | Membership | Người chưa vào họ gửi `POST /join-requests` bằng mã dòng họ hoặc mã chi → hiện `pending.html`, cho phép hủy; chặn gửi trùng (`409 CONFLICT_001`) và chặn `SYSTEM_ADMIN` | Quân | Chưa chạy | — | — | |
| TC-JOIN-02 | FR-11 | Membership | Duyệt yêu cầu gia nhập kèm gợi ý hồ sơ trùng họ tên + ngày sinh; người được duyệt gọi API cây được ngay không cần đăng nhập lại | Quân | Chưa chạy | — | — | |
| TC-JOIN-03 | FR-11 | Membership | Từ chối yêu cầu gia nhập bắt buộc lý do; hai người duyệt đồng thời chỉ một lần thành công, lần sau trả `409`; Trưởng chi không duyệt được chi khác (`403 PERM_001`) | Quân | Chưa chạy | — | — | |
| TC-JOIN-04 | FR-13 | Membership | Gắn và thay tài khoản cho hồ sơ (bắt buộc lý do, khóa tài khoản cũ); chặn gắn cho người dưới 16 tuổi | Quân | Chưa chạy | — | — | |
| TC-JOIN-05 | FR-14, FR-15 | Membership | Danh sách tài khoản dòng họ (`family-roles.html`); bổ nhiệm và thu quyền Trưởng chi có hiệu lực ngay ở yêu cầu kế tiếp | Quân | Chưa chạy | — | — | |
| TC-REL-01 | FR-27, SRS-21/22 | Genealogy | Nối cha/mẹ – con (`BIOLOGICAL`, `ADOPTED`, `STEP`); chặn tối đa 1 cha ruột + 1 mẹ ruột (`GEN_001`), chặn vòng lặp tổ tiên (`GEN_002`), giới tính `OTHER` bắt buộc chọn vai cha/mẹ, con đã có chi giữ nguyên chi | Minh Hiếu | Chưa chạy | — | — | |
| TC-REL-02 | FR-27 | Genealogy | Cảnh báo khi cha/mẹ hơn con dưới 15 tuổi (vẫn cho lưu khi xác nhận); gỡ quan hệ `DELETE /persons/{id}/parents/{parentId}` | Minh Hiếu | Chưa chạy | — | — | |
| TC-REL-03 | FR-28 | Genealogy | Tạo, sửa, ly hôn, tái hôn (`MARRIED`/`DIVORCED`/`WIDOWED`); chặn 2 hôn nhân `MARRIED` đồng thời, chặn trực hệ và anh chị em ruột | Minh Hiếu | Chưa chạy | — | — | |
| TC-H-06 | FR-29, SRS-19/20, NFR-33 | Genealogy | Đánh dấu đã mất (ngày dương hoặc âm) trong 1 giao dịch: chuyển hôn nhân sang `WIDOWED`, khóa tài khoản, lưu ngày giỗ âm; gỡ đánh dấu nhầm khôi phục đúng hôn nhân nếu người kia còn sống và chưa tái hôn | Minh Hiếu | Chưa chạy | — | — | |
| TC-REL-04 | FR-30 | Genealogy | Con ruột gửi báo mất; người thân hợp lệ xác nhận (người ngoài bị chặn); báo mất tự hết hạn sau 7 ngày qua bộ lập lịch | Minh Hiếu | Chưa chạy | — | — | |
| TC-REL-05 | FR-31, SRS-23 | Genealogy | Tính đời tự động: cha mẹ khác đời theo cha ruột trước, dâu/rể giữ đời vợ/chồng kể cả khi góa hoặc ly hôn; tự tính lại khi đổi quan hệ | Minh Hiếu | Chưa chạy | — | — | |
| TC-H-08 | FR-46, FR-47, SRS-25 | Directory | Khai báo và sửa nghề nghiệp, học vấn ở `person.html`; Trưởng chi/Trưởng họ khai thay hồ sơ chưa gắn tài khoản | Minh Hiếu | Chưa chạy | — | — | |
| TC-TREE-03 | FR-34 | Tree | Mở rộng và thu gọn nhánh theo `rootId` trên `tree.html`, giữ nguyên vị trí màn hình đang xem | Khôi | Chưa chạy | — | — | |
| TC-TREE-04 | FR-35 | Tree | Hiển thị vợ chồng cạnh nhau (kể cả tái hôn nhiều lần), nhãn `"Đã ly hôn"`, nét đứt cho con nuôi/con kế | Khôi | Chưa chạy | — | — | |
| TC-TREE-05 | FR-36 | Tree | Bấm thẻ trên cây mở bảng thông tin bên cạnh theo quyền (`MEMBER` không thấy nút sửa/thêm) | Khôi | Chưa chạy | — | — | |
| TC-TREE-06 | FR-37, NFR-33 | Tree | Thêm Con, Cha/Mẹ, Vợ/Chồng ngay trên cây trong 1 giao dịch (`POST /persons/{id}/relatives`); thêm con điền sẵn cha/mẹ còn lại; lỗi giữa chừng không sinh hồ sơ thừa | Khôi | Chưa chạy | — | — | |
| TC-EVT-05 | FR-55 | Events | Đăng ký tham dự sự kiện (`PUT /events/{id}/rsvp`: Tham dự / Không / Có thể) ở `event.html`, đổi lựa chọn không trùng bản ghi | Thùy Dương | Chưa chạy | — | — | |
| TC-CAL-01 | FR-60, SRS-16 | Calendar | Ô nhập ngày âm lịch dùng chung (`lunar-date.js`): chọn dương/âm, tháng nhuận, quy đổi và hiện cả hai cách ghi | Thùy Dương | Chưa chạy | — | — | |
| TC-CAL-02 | FR-61, SRS-32 | Calendar | Tính ngày giỗ âm lịch từ ngày mất; mất tháng nhuận luôn giỗ tháng chính; mất ngày 30 tháng thiếu giỗ ngày 29; tổ tiên không rõ năm mất nhập trực tiếp ngày tháng giỗ | Thùy Dương | Chưa chạy | — | — | |
| TC-CAL-03 | FR-62, SRS-40 | Calendar | Lịch giỗ 12 tháng tới (`GET /families/{id}/death-anniversaries`): hiện `"Giỗ đầu"` / `"Giỗ lần thứ n"`, lọc chi/đời; trẻ `<16` đã mất bị ẩn với `MEMBER` (mở trực tiếp trả `404`) | Thùy Dương | Chưa chạy | — | — | |
| TC-CAL-04 | FR-63 | Calendar | Lịch tháng âm dương (`calendar.html`): làm nổi bật mùng 1 và rằm, hiển thị ngày giỗ và sự kiện, công cụ đổi ngày khớp lịch Việt Nam | Thùy Dương | Chưa chạy | — | — | |
| TC-COM-03 | FR-66, SRS-29 | Community | Đăng bài phạm vi `FAMILY`, `BRANCH`, `DESCENDANTS`; người ngoài phạm vi không thấy kể cả gọi thẳng `GET /posts/{id}` (`403 PERM_001`); sửa bài giữ nguyên `audience` cũ | Sơn | Chưa chạy | — | — | |
| TC-COM-05 | FR-67, SRS-30 | Community | Thêm bình luận, trả lời bình luận 1 cấp trên `feed.html`; chặn trả lời cấp 2 (`400 VALID_001`); xóa bình luận gốc xóa mềm luôn trả lời con; chặn khác họ (`403 PERM_001`) | Sơn | Chưa chạy | — | — | |
| TC-COM-07 | FR-72 | Notification | Đủ loại thông báo (`POST_COMMENTED`, `COMMENT_REPLIED`, duyệt gia nhập, báo mất...); bấm vào toast hoặc dòng thông báo đi đúng trang đích, không tự báo chính mình và không trùng | Sơn | Chưa chạy | — | — | |
| TC-RT-01 | FR-73, NFR-23 | Realtime (SSE) | Cấp vé `POST /notifications/stream-tickets` (hạn 60 giây, `typ="sse"`); vé hết hạn/sai/access token bị từ chối `401 AUTH_002`; tài khoản bị khóa trả `403 AUTH_003`; Nginx không ghi `?ticket=` vào log | Sơn | Chưa chạy | — | — | |
| TC-RT-02 | FR-73, NFR-06 | Realtime (SSE) | Hai trình duyệt, hai tài khoản: bình luận bên này → bên kia tăng số chuông và hiện toast dưới 2 giây, không tải lại trang; giao dịch lỗi hoàn tác thì không đẩy thông báo | Sơn | Chưa chạy | — | — | |
| TC-RT-03 | FR-74, NFR-36, SRS-31 | Realtime (SSE) | Ngắt mạng 1 phút (hoặc khởi động lại backend), tạo 3 thông báo → trình duyệt tự nối lại trong ≤ 5 giây, hiện chấm `"Đang kết nối lại"` lúc mất mạng và nhận bù đủ 3 thông báo đúng thứ tự `created_at`, không trùng | Sơn | Chưa chạy | — | — | |

---

## 2. Ca kiểm thử phi chức năng & nghiệm thu bổ sung Tuần 3 (5 ca)

| Mã TC | Mã NFR | Module | Kịch bản kiểm thử | Chỉ tiêu mong đợi | Phụ trách | Kết quả |
|---|---|---|---|---|---|---|
| TC-W3-01 | FR-73 | Realtime (Multi-tab) | Mở 3 tab trình duyệt cùng 1 tài khoản | Nhờ Web Locks + `BroadcastChannel`, tab Network chỉ có **1 kết nối** `/api/v1/notifications/stream`; đóng tab trưởng thì tab khác tự tiếp nhận kết nối. | Sơn | Chưa chạy |
| TC-W3-02 | NFR-11 | Realtime (Load) | Mở 100 kết nối SSE đồng thời cùng lúc | 100 kết nối giữ ổn định, các API thường vẫn phản hồi `< 500 ms`; đóng kết nối thì bộ đăng ký dọn sạch về `0` (không rò rỉ bộ nhớ). | Sơn | Chưa chạy |
| TC-W3-03 | NFR-04 | Tree (FPS) | Phóng to, thu nhỏ, kéo cây với 500 thẻ | Đạt tối thiểu **30 khung hình/giây** trên máy tính phổ thông; ghi kết quả đo vào PR. | Khôi | Chưa chạy |
| TC-W3-04 | NFR-07 | Calendar (Speed) | Gọi API lịch giỗ 12 tháng với dòng họ 5.000 người | Thời gian phản hồi dưới **1 giây**. | Thùy Dương | Chưa chạy |
| TC-W3-05 | NFR-20 | MediaCommand | Gắn tệp qua `MediaCommand`, xóa chủ sở hữu xóa mềm tệp, chạy `cleanupOrphaned` | Tệp mồ côi quá hạn bị xóa mềm và xóa khỏi volume `uploads`; tệp đã gắn được giữ nguyên. | Sơn | Chưa chạy |

---

## 3. Luồng tích hợp cuối Tuần 3 (Thứ 5, 07/01/2027 – 2 trình duyệt)

Kiểm thử xuyên suốt bằng 2 trình duyệt (Trình duyệt 1: Trưởng họ; Trình duyệt 2: Thành viên mới) trên `http://localhost`:
1. Trình duyệt 2 đăng ký tài khoản mới → nhập mã dòng họ ở `join-family.html` → vào trang `pending.html`.
2. Trình duyệt 1 nhận thông báo tức thời (`< 2s`) → mở `join-requests.html` → duyệt và gắn hồ sơ gợi ý.
3. Trình duyệt 2 nhận thông báo đã duyệt ngay trên màn hình → vào `tree.html` xem cây ngay mà không cần đăng nhập lại.
4. Trình duyệt 1 thêm người thân ngay trên cây (`tree.html`) → kiểm tra số đời tự tính đúng.
5. Trình duyệt 1 đánh dấu một người đã mất (hoặc Trình duyệt 2 là con ruột báo mất và người thân xác nhận) → mở `calendar.html` thấy ngày giỗ âm lịch hiện đúng trên lịch tháng và lịch giỗ 12 tháng.
6. Trình duyệt 1 đăng bài trên `feed.html`, Trình duyệt 2 bình luận và Trình duyệt 1 trả lời cấp 1 → hai bên thấy toast và số trên chuông cập nhật tức thời trong `< 2s`.

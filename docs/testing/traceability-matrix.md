# Ma trận truy vết yêu cầu (FR ↔ Test Case)

- **Phiên bản:** 0.2 (đã sửa đúng mã FR theo bảng đối chiếu SRS trong góp ý PR 11)
- **Ngày cập nhật:** 24/12/2026
- **Người tổng hợp:** Sơn (QA Lead)
- **Nguồn test case hiện có:**
  - Tường (`docs/testing/test-cases-auth.md`, đã gộp `main`): **28 test case** (`TC-AUTH-01` – `TC-AUTH-28`)
  - Minh Hiếu (`docs/testing/test-cases-persons.md`, PR #9 đang mở): **10 test case** (`TC-H-01` – `TC-H-10`, mã tạm)
  - Thùy Dương (`docs/testing/test-cases-nguoi5.xlsx`, PR #5 đang mở): **10 test case** (`TC-EVT/CAL/BAK-xx`)
  - Sơn (`docs/testing/test-cases-community.md`, nhánh hiện tại): **13 test case** (`TC-COM-01` – `TC-COM-13`)
  - Quân: **0 test case** (`CHƯA NHẬN`)
  - Khôi: **0 test case** (`CHƯA NHẬN`)

> **Tổng cộng hiện có:** **61 test case** (28 + 10 + 10 + 13), đã xuất ra [test-cases.xlsx](test-cases.xlsx) và [test-cases.csv](test-cases.csv). Không tự bịa test case cho phần chưa nhận.

---

## 1. Tổng hợp độ bao phủ theo module

| Module / Nhóm FR | Phạm vi FR | Tổng FR | FR đã có TC | FR chưa có TC | Trạng thái |
|---|---|---|---|---|---|
| Tài khoản, xác thực, quản trị (Tường) | FR-01–09, FR-78, FR-79, FR-84, FR-87, FR-88 | 14 | 14 | 0 | Đầy đủ |
| Dòng họ, chi họ, gia nhập, thống kê (Quân) | FR-10–21, FR-80–83 | 16 | 0 | 16 | **Thiếu – Chờ Quân** |
| Thành viên, quan hệ, báo mất, danh bạ, di sản (Minh Hiếu) | FR-22–31, FR-44–53 | 20 | 20 | 0 | Đủ mã FR (cần cập nhật khi PR #9 sửa xong) |
| Cây gia phả tương tác, xưng hô (Khôi) | FR-32–43 | 12 | 0 | 12 | **Thiếu – Chờ Khôi** |
| Sự kiện, lịch âm, ngày giỗ, sao lưu (Thùy Dương) | FR-54–64, FR-86 | 12 | 7 | 5 | **Thiếu FR-57, FR-58, FR-60, FR-62, FR-63** |
| Cộng đồng, thông báo, kiểm duyệt (Sơn) | FR-65–77, FR-85 | 14 | 14 | 0 | **Đầy đủ (đã sửa đúng mã FR & thêm TC-COM-13 cho FR-75)** |
| **Tổng cộng** | **FR-01 đến FR-88** | **88** | **55** | **33** | **62.5%** |

---

## 2. Chi tiết truy vết phần Sơn (đã đối chiếu bảng 3.1 góp ý PR 11)

| FR ID | Nội dung theo SRS | Test Case ID | Trạng thái |
|---|---|---|---|
| FR-65 | Đăng bài viết (Thường / Tin tức) | TC-COM-01, TC-COM-02, TC-COM-09 | Đã phủ |
| FR-66 | Chọn người xem bài | TC-COM-01 | Đã phủ |
| FR-67 | Bình luận và trả lời bình luận | TC-COM-03 | Đã phủ |
| FR-68 | Cảm xúc | TC-COM-04 | Đã phủ |
| FR-69 | Đăng thông báo dòng họ (gồm cả ghim lên đầu) | TC-COM-05 | Đã phủ |
| FR-70 | Báo cáo vi phạm | TC-COM-10 | Đã phủ |
| FR-71 | Xem thông báo, số chưa đọc và đánh dấu đã đọc | TC-COM-06 | Đã phủ |
| FR-72 | Sinh thông báo cho các sự kiện nghiệp vụ | TC-COM-03, TC-COM-06 | Đã phủ |
| FR-73 | Thông báo tức thời qua SSE (< 2s) | TC-COM-07 | Đã phủ |
| FR-74 | Kết nối lại, heartbeat 25s, nhận bù `lastEventId` | TC-COM-08 | Đã phủ |
| FR-75 | Cập nhật tức thời khác (trang Đang chờ duyệt, số yêu cầu chờ) | TC-COM-13 | Đã phủ |
| FR-76 | Xử lý báo cáo (ẩn, bỏ qua, khôi phục; gửi TB người báo & tác giả) | TC-COM-11, TC-COM-12 | Đã phủ |
| FR-77 | Gỡ nội dung / bình luận vi phạm | TC-COM-11, TC-COM-12 | Đã phủ |
| FR-85 | Kiểm duyệt nội dung phía quản trị | TC-COM-11, TC-COM-12 | Đã phủ |

## 3. Các nhóm khác

- **Tường (14/14 FR):** FR-01–09, FR-78, FR-79, FR-84, FR-87, FR-88 → xem `test-cases-auth.md`.
- **Quân (0/16 FR):** chưa nhận FR-10–21, FR-80–83.
- **Minh Hiếu (20/20 FR, mã tạm PR #9):** FR-22–31, FR-44–53 → `TC-H-01` đến `TC-H-10`.
- **Khôi (0/12 FR):** chưa nhận FR-32–43.
- **Thùy Dương (7/12 FR, PR #5):** FR-54, FR-55, FR-56 (cần xác nhận `TC-EVT-05`), FR-59, FR-61, FR-64, FR-86. Thiếu FR-57, FR-58, FR-60, FR-62, FR-63.

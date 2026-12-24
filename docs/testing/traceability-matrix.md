# Ma trận truy vết yêu cầu (FR ↔ Test Case)

- **Phiên bản:** 0.1 (Sprint 1 – `docs-w1`)
- **Ngày cập nhật:** 24/12/2026
- **Người tổng hợp:** Người 6 – Nguyễn Thái Sơn (QA Lead)
- **Nguồn test case hiện có:**
  - Người 1 (`docs/testing/test-cases-auth.md`, đã gộp `main`): **28 test case** (`TC-AUTH-01` – `TC-AUTH-28`)
  - Người 3 (`docs/testing/test-cases-persons.md`, PR #9 đang mở): **10 test case** (`TC-H-01` – `TC-H-10`, mã tạm)
  - Người 5 (`docs/testing/test-cases-nguoi5.xlsx`, PR #5 đang mở): **10 test case** (`TC-EVT/CAL/BAK-xx`)
  - Người 6 (`docs/testing/test-cases-community.md`, nhánh hiện tại): **12 test case** (`TC-COM-01` – `TC-COM-12`)
  - Người 2: **0 test case** (`CHƯA NHẬN`)
  - Người 4: **0 test case** (`CHƯA NHẬN`)

> **Tổng cộng hiện có:** 60 test case (28 + 10 + 10 + 12). Không tự bịa test case cho phần chưa nhận.

---

## 1. Tổng hợp độ bao phủ theo module

| Module / Nhóm FR | Phạm vi FR | Tổng FR | FR đã có TC | FR chưa có TC | Trạng thái |
|---|---|---|---|---|---|
| Tài khoản, xác thực, quản trị (Người 1) | FR-01–09, FR-78, FR-79, FR-84, FR-87, FR-88 | 14 | 14 | 0 | Đầy đủ |
| Dòng họ, chi họ, gia nhập, thống kê (Người 2) | FR-10–21, FR-80–83 | 16 | 0 | 16 | **Thiếu – Chờ Người 2** |
| Thành viên, quan hệ, báo mất, danh bạ, di sản (Người 3) | FR-22–31, FR-44–53 | 20 | 20 | 0 | Đủ mã FR (cần tách TC chi tiết nếu cần) |
| Cây gia phả tương tác, xưng hô (Người 4) | FR-32–43 | 12 | 0 | 12 | **Thiếu – Chờ Người 4** |
| Sự kiện, lịch âm, ngày giỗ, sao lưu (Người 5) | FR-54–64, FR-86 | 12 | 7 | 5 | **Thiếu FR-57, FR-58, FR-60, FR-62, FR-63** |
| Cộng đồng, thông báo, kiểm duyệt (Người 6) | FR-65–77, FR-85 | 14 | 14 | 0 | Đầy đủ |
| **Tổng cộng** | **FR-01 đến FR-88** | **88** | **55** | **33** | **62.5%** |

---

## 2. Chi tiết truy vết theo từng nhóm

### 2.1 Người 1 – Tài khoản, xác thực, quản trị (14/14 FR)

| FR ID | Test Case ID | Trạng thái |
|---|---|---|
| FR-01 | TC-AUTH-01, TC-AUTH-02, TC-AUTH-03, TC-AUTH-04 | Đã phủ |
| FR-02 | TC-AUTH-05, TC-AUTH-06 | Đã phủ |
| FR-03 | TC-AUTH-08 | Đã phủ |
| FR-04 | TC-AUTH-09 | Đã phủ |
| FR-05 | TC-AUTH-11, TC-AUTH-12 | Đã phủ |
| FR-06 | TC-AUTH-07 | Đã phủ |
| FR-07 | TC-AUTH-13, TC-AUTH-14, TC-AUTH-15, TC-AUTH-16 | Đã phủ |
| FR-08 | TC-AUTH-10, TC-AUTH-16, TC-AUTH-22 | Đã phủ |
| FR-09 | TC-AUTH-17 | Đã phủ |
| FR-78 | TC-AUTH-23, TC-AUTH-24 | Đã phủ |
| FR-79 | TC-AUTH-23 | Đã phủ |
| FR-84 | TC-AUTH-18, TC-AUTH-19, TC-AUTH-20, TC-AUTH-21, TC-AUTH-22 | Đã phủ |
| FR-87 | TC-AUTH-25, TC-AUTH-26 | Đã phủ |
| FR-88 | TC-AUTH-27, TC-AUTH-28 | Đã phủ |

### 2.2 Người 2 – Dòng họ, chi họ, gia nhập, thống kê (0/16 FR)

- **Chưa có test case:** FR-10 đến FR-21, FR-80 đến FR-83.
- **Hành động:** Nhắc Người 2 (Quân) gửi tối thiểu 10 test case kèm cột FR, Priority, Test Type.

### 2.3 Người 3 – Thành viên, quan hệ, danh bạ, di sản (20/20 FR – mã tạm PR #9)

| FR ID | Test Case ID | Trạng thái |
|---|---|---|
| FR-22, FR-23 | TC-H-01 (và TC-H-06 cho FR-23) | Đã phủ (tạm) |
| FR-24, FR-25, FR-26 | TC-H-02 | Đã phủ (tạm) |
| FR-27 | TC-H-03, TC-H-04 | Đã phủ (tạm) |
| FR-28 | TC-H-05 | Đã phủ (tạm) |
| FR-29 | TC-H-06 | Đã phủ (tạm) |
| FR-30 | TC-H-07 | Đã phủ (tạm) |
| FR-31 | TC-H-03, TC-H-05 | Đã phủ (tạm) |
| FR-44, FR-45, FR-48 | TC-H-02 | Đã phủ (tạm) |
| FR-46, FR-47 | TC-H-08 | Đã phủ (tạm) |
| FR-49, FR-50, FR-51 | TC-H-09 | Đã phủ (tạm) |
| FR-52, FR-53 | TC-H-10 | Đã phủ (tạm) |

### 2.4 Người 4 – Cây gia phả tương tác, xưng hô (0/12 FR)

- **Chưa có test case:** FR-32 đến FR-43.
- **Hành động:** Nhắc Người 4 (Khôi) gửi tối thiểu 10 test case.

### 2.5 Người 5 – Sự kiện, lịch âm, sao lưu (7/12 FR – PR #5)

| FR ID | Test Case ID | Trạng thái / Lưu ý |
|---|---|---|
| FR-54 | TC-EVT-01, TC-EVT-02, TC-EVT-04 | Đã phủ |
| FR-55 | TC-EVT-03 | Đã phủ |
| FR-56 | TC-EVT-05 | **Cần kiểm tra (M9):** `plan.md` ghi FR-56 là nhắc lịch, TC-EVT-05 ghi điểm danh |
| FR-57 | — | **Chưa có TC** (Ảnh sự kiện) |
| FR-58 | — | **Chưa có TC** (Nhắc lịch 24h / 1h) |
| FR-59 | TC-CAL-06 | Đã phủ |
| FR-60 | — | **Chưa có TC** (Ô nhập ngày âm lịch) |
| FR-61 | TC-CAL-07, TC-CAL-08 | Đã phủ |
| FR-62, FR-63 | — | **Chưa có TC** (Lịch tháng / ngày giỗ) |
| FR-64 | TC-CAL-09 | Đã phủ |
| FR-86 | TC-BAK-10 | Đã phủ |

### 2.6 Người 6 – Cộng đồng, thông báo, kiểm duyệt (14/14 FR)

| FR ID | Test Case ID | Trạng thái |
|---|---|---|
| FR-65 | TC-COM-01, TC-COM-02, TC-COM-09 | Đã phủ |
| FR-66 | TC-COM-03 | Đã phủ |
| FR-67 | TC-COM-04 | Đã phủ |
| FR-68 | TC-COM-01 | Đã phủ |
| FR-69 | TC-COM-05 | Đã phủ |
| FR-70 | TC-COM-05 | Đã phủ |
| FR-71 | TC-COM-06 | Đã phủ |
| FR-72 | TC-COM-03, TC-COM-06 | Đã phủ |
| FR-73 | TC-COM-07 | Đã phủ |
| FR-74 | TC-COM-08 | Đã phủ |
| FR-75 | TC-COM-10 | Đã phủ |
| FR-76 | TC-COM-11, TC-COM-12 | Đã phủ |
| FR-77 | TC-COM-11, TC-COM-12 | Đã phủ |
| FR-85 | TC-COM-11, TC-COM-12 | Đã phủ |

---

## 3. Kiểm tra Test Case chưa liên kết FR

- Hiện tại **0** test case chưa có mã FR trong 60 test case đã thu thập.
- Lưu ý cần chuẩn hóa khi gộp vào `test-cases.xlsx`:
  - `test-cases-persons.md` dùng mã tạm `TC-H-xx` → đổi sang `TC-PER-xx` hoặc thống nhất tiền tố nhóm.
  - Bổ sung cột `Priority` và `Test Type` cho các test case của Người 1, 3, 5 khi chuẩn hóa.

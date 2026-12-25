# Kế hoạch kiểm thử (Test Plan) – Website Cây Gia Phả Tương Tác

- **Phiên bản:** 0.1 (Sprint 1 – `docs-w1`)
- **Ngày lập:** 24/12/2026, cập nhật 25/12/2026
- **Người phụ trách:** Thái Sơn (Người 6)
- **Trạng thái:** Bản 0.1, đã tổng hợp test case của cả 6 thành viên. Chưa case nào được chạy vì tuần 1 chưa có mã.

---

## 1. Giới thiệu (Introduction)

Tài liệu này mô tả mục tiêu, phạm vi, chiến lược, môi trường, vai trò, tiêu chí vào/ra, quy trình quản lý lỗi và rủi ro kiểm thử cho dự án **Website Cây Gia Phả Tương Tác** (Nhóm 2, kiến trúc Modular Monolith Java Spring Boot + HTML/CSS/JS thuần + MySQL 8.4 + Nginx + SSE).

Tài liệu tham chiếu:
- [README.md](../../README.md) (mục 2c: UC01–UC30, FR-01–FR-88; mục 2d: NFR)
- [CONTRIBUTING.md](../../CONTRIBUTING.md) (quy ước API, bảo mật, mã lỗi, kiểm thử)
- [docs/project/plan.md](../project/plan.md) (lộ trình 5 tuần và rủi ro)
- [docs/requirements/srs-issues.md](../requirements/srs-issues.md) (danh sách vấn đề SRS đã chốt của nhóm)
- [docs/openapi/common.yaml](../openapi/common.yaml) (hợp đồng phản hồi và mã lỗi dùng chung)

## 2. Mục tiêu kiểm thử (Test Objectives)

1. Xác minh các chức năng cốt lõi từ FR-01 đến FR-88 hoạt động đúng đặc tả SRS và hợp đồng OpenAPI.
2. Đảm bảo an toàn và quyền riêng tư: cách ly dữ liệu giữa các dòng họ (kiểm thử IDOR – thành viên dòng họ A không đọc/sửa được dữ liệu dòng họ B), phân quyền theo vai trò và phạm vi chi (FR-08), bảo vệ dữ liệu cá nhân (Luật 91/2025/QH15).
3. Đảm bảo an toàn tải tệp (NFR-20): kiểm tra dung lượng, MIME type và chữ ký thực tế (magic bytes), lưu ngoài webroot bằng tên UUID.
4. Xác nhận độ ổn định của thông báo tức thời qua Server-Sent Events (SSE): giao nhận trong < 2 giây, heartbeat 25 giây, reconnect trong < 5 giây, nhận bù qua `lastEventId`.
5. Đạt độ bao phủ kiểm thử tầng Service tối thiểu **70%** và không còn lỗi mức **Nghiêm trọng (Critical)** hoặc **Cao (High)** trước khi phát hành `v1.0`.

## 3. Phạm vi kiểm thử (Test Scope)

### 3.1 Trong phạm vi (In Scope)

| Phân hệ | Mã FR | Phụ trách | Số test case | Tệp nguồn |
|---|---|---|---|---|
| Tài khoản, xác thực, quản trị | FR-01–09, FR-78, FR-79, FR-84, FR-87, FR-88 | Duy Tường | 28 | [test-cases-auth.md](test-cases-auth.md) |
| Dòng họ, chi họ, gia nhập, thống kê | FR-10–21, FR-80–83 | Quân | 19 | [test-cases-family.md](test-cases-family.md) |
| Thành viên, quan hệ, báo mất, danh bạ, di sản | FR-22–31, FR-44–53 | Minh Hiếu | 10 | [test-cases-persons.md](test-cases-persons.md) |
| Cây gia phả tương tác, tra cứu xưng hô | FR-32–43 | Khôi | 10 | [test-cases-tree.md](test-cases-tree.md) |
| Sự kiện, lịch âm, ngày giỗ, sao lưu | FR-54–64, FR-86 | Thùy Dương | 10 | [test-cases-nguoi5.xlsx](test-cases-nguoi5.xlsx) |
| Bảng tin, thông báo tức thời, kiểm duyệt, tải tệp | FR-65–77, FR-85 | Thái Sơn | 13 | [test-cases-community.md](test-cases-community.md) |

Tổng: **90 test case** (28 + 19 + 10 + 10 + 10 + 13), gộp tại [test-cases.xlsx](test-cases.xlsx) và [test-cases.csv](test-cases.csv). Đã phủ 84/88 FR, trong đó đủ 41/41 FR ưu tiên Cao. Còn 4 FR chưa có test case (FR-57, FR-58, FR-60, FR-63), Thùy Dương bổ sung khi làm module sự kiện; xem [traceability-matrix.md](traceability-matrix.md).

### 3.2 Ngoài phạm vi (Out of Scope)

Theo `README.md` mục 3:
- Trí tuệ nhân tạo (AI).
- Ứng dụng di động cài riêng (native mobile app).
- Gửi email, SMS, thông báo đẩy khi đã đóng trình duyệt (Web Push).
- Đăng nhập mạng xã hội (Google/Facebook), xác thực hai lớp (2FA).
- Giao diện đa ngôn ngữ.
- Cây gia phả công khai cho người ngoài dòng họ.
- Xóa tài khoản người dùng (theo SRS-15).

## 4. Chiến lược kiểm thử (Test Strategy)

| Cấp độ / Loại kiểm thử | Công cụ / Kỹ thuật | Tần suất | Phụ trách |
|---|---|---|---|
| **Unit Test** | JUnit 5, Mockito (kiểm thử tầng Service, `LunarCalendar`, `FileTypeDetector`, `StreamTicketService`) | Mỗi PR / CI | Từng thành viên theo module |
| **Integration / API Test** | Spring Boot Test trên MySQL 8.4 thật, Postman collection | Tuần 2–5, mỗi PR quan trọng | Chủ module & Thái Sơn |
| **UI / Manual Cross-testing** | Kiểm thử chéo theo test case trên Chrome, Edge, Firefox, Safari (responsive 360px – 2560px) | Tuần 5 (Thứ 2 18/01) | Cả nhóm (Thái Sơn điều phối) |
| **Security & IDOR Test** | Kiểm tra ma trận quyền (A không truy cập B), tải tệp giả mạo, OWASP ZAP (tuần 4) | Tuần 3–5 | Tường, Thái Sơn & cả nhóm |
| **Realtime (SSE) Test** | Kiểm tra nhiều tab, ngắt mạng tạm thời, nhận bù `lastEventId`, đóng tab giải phóng emitter | Tuần 3–5 | Thái Sơn |
| **Regression Test** | Chạy lại test suite tự động và các luồng trọng yếu sau khi sửa lỗi | Trước `v1.0-rc1` và `v1.0` | Thái Sơn & Thùy Dương (CI) |

## 5. Môi trường kiểm thử (Test Environment)

- **Hệ thống chạy cục bộ qua Docker Compose:**
  - `nginx:1.27` (cổng `80`, proxy `/api/` và `/swagger/`, tắt buffering cho SSE).
  - `backend` (Java 17, Spring Boot 3.3, cổng nội bộ `8080`, health check `/actuator/health`).
  - `mysql:8.4` (utf8mb4, Flyway migration `V1`–`V5` + `R__seed_demo.sql`).
- **Tài khoản kiểm thử mẫu:** dùng dữ liệu giả hoàn toàn (chưa xác minh, Thành viên họ A, Thành viên họ B, Trưởng chi, Trưởng họ, 2 Quản trị viên). **Không đưa dữ liệu cá nhân thật hoặc mật khẩu lên GitHub.**
- **Trình duyệt mục tiêu:** 2 phiên bản mới nhất của Chrome, Edge, Firefox, Safari; kích thước màn hình từ 360 px đến 2560 px.
- **CI:** GitHub Actions (`.github/workflows/ci.yml`).

## 6. Vai trò và trách nhiệm (Test Roles)

| Vai trò | Người phụ trách | Trách nhiệm |
|---|---|---|
| Phụ trách kiểm thử | Thái Sơn | Quản lý Test Plan, tổng hợp test case, theo dõi ma trận truy vết, điều phối kiểm thử chéo và lập Test Report |
| Chủ module (Dev/Tester) | Cả 6 thành viên | Viết unit test, API test, đóng góp tối thiểu 10 test case cho module của mình, sửa lỗi thuộc phần mình |
| CI & Môi trường | Thùy Dương | Duy trì Docker Compose, GitHub Actions, kiểm thử sao lưu/khôi phục và độ chính xác âm lịch |
| Duyệt PR & Bảo mật | Tường | Kiểm tra quy ước, duyệt PR, rà soát phân quyền và bảo mật toàn hệ thống |

### Phân công kiểm tra nhóm NFR bổ sung (theo SRS-34)

| Người phụ trách kiểm tra | Danh sách NFR |
|---|---|
| **Tường** | NFR-12, NFR-13, NFR-34, NFR-35, NFR-45, NFR-52 |
| **Khôi** | NFR-39, NFR-40, NFR-41, NFR-56 |
| **Thùy Dương** | NFR-49, NFR-55 |

## 7. Tiêu chí vào / ra (Entry & Exit Criteria)

### Entry Criteria (trước khi bắt đầu kiểm thử hệ thống / kiểm thử chéo)
- Mã nguồn biên dịch thành công, CI xanh trên `main`.
- Hệ thống khởi động được bằng `docker compose up -d --build` và có dữ liệu mẫu `R__seed_demo.sql`.
- Các hợp đồng OpenAPI tương ứng đã được thống nhất.
- Bộ test case đã được rà soát và không còn mã trùng lặp.

### Exit Criteria (để chốt `v1.0`)
- 100% FR ưu tiên Cao có test case và đã có kết quả chạy thực tế.
- Độ bao phủ kiểm thử tầng Service ≥ **70%**.
- **0 lỗi mức Nghiêm trọng (Critical)** và **0 lỗi mức Cao (High)** còn mở.
- 100% API dòng họ vượt qua kiểm thử cách ly dữ liệu chéo (IDOR).
- Dữ liệu quy đổi âm lịch khớp 100% với `docs/testdata/lunar-calendar.csv`.
- Đã hoàn thành Test Report và tổng duyệt ít nhất 2 lần.

## 8. Sản phẩm bàn giao kiểm thử (Test Deliverables)

1. `docs/testing/test-plan.md` (tài liệu này).
2. Các tệp test case theo module: `test-cases-auth.md`, `test-cases-family.md`, `test-cases-persons.md`, `test-cases-tree.md`, `test-cases-nguoi5.xlsx`, `test-cases-community.md`.
3. `docs/testing/test-cases.xlsx` và `test-cases.csv` (bản tổng hợp 90 ca của cả 6 thành viên).
4. `docs/testing/traceability-matrix.md` (ma trận truy vết FR ↔ Test Case).
5. Test Report tổng kết (Sprint 5, hạn Thứ 7 23/01/2027).

## 9. Quản lý lỗi (Defect Management)

Mức độ nghiêm trọng (Severity):
- **Critical (Nghiêm trọng):** Hệ thống sập, mất dữ liệu, lộ dữ liệu dòng họ khác (IDOR), vượt quyền quản trị, lộ mật khẩu/token. Phải sửa ngay.
- **High (Cao):** Chức năng cốt lõi không chạy được, sai ngày giỗ âm lịch, rò rỉ bộ nhớ SSE, lỗi tải tệp bảo mật. Phải sửa trước `v1.0-rc1`.
- **Medium (Trung bình):** Lỗi chức năng phụ có cách đi vòng, lỗi hiển thị dữ liệu không gây sai nghiệp vụ.
- **Low (Thấp):** Lỗi chính tả, căn chỉnh giao diện nhỏ, cải thiện trải nghiệm.

### Mẫu báo lỗi

| Trường | Nội dung |
|---|---|
| Tiêu đề | `[Module] mô tả ngắn` |
| Mã test case, mã FR | Ví dụ `TC-COM-03`, `FR-67` |
| Mức độ | Nghiêm trọng, Cao, Trung bình, Thấp |
| Môi trường | Trình duyệt, kích thước màn hình, commit |
| Các bước tái hiện | Từng bước, kèm vai trò tài khoản và dữ liệu giả đã dùng |
| Kết quả mong đợi, kết quả thực tế | Kèm mã lỗi API, ảnh chụp đã che thông tin cá nhân |

Quy trình: Ghi nhận lỗi qua GitHub Issues → Gán nhãn mức độ + module → Chủ module sửa trên nhánh `fix/<ten>-w<tuan>-<viec>` → Kiểm thử lại và đóng issue khi đạt.

## 10. Rủi ro và biện pháp giảm thiểu (Risks & Mitigation)

Tham chiếu [plan.md](../project/plan.md) mục 7:

| Mã | Rủi ro | Biện pháp giảm thiểu | Người theo dõi |
|---|---|---|---|
| R-18 | Thông báo SSE tới trễ hoặc rò bộ nhớ | Tắt buffering/gzip SSE ở Nginx; gỡ emitter trong `onCompletion`, `onTimeout`, `onError` | Thái Sơn |
| R-19 | API tải tệp `/media` trễ làm chặn module khác | Ưu tiên hoàn thiện `/media` trước bảng tin; Minh Hiếu và Thùy Dương test phần không ảnh trước | Thái Sơn |
| R-22 | Kiểm thử chéo bị bỏ dở do bận sửa lỗi | Dành riêng Thứ 2 tuần 5 chỉ kiểm thử, Thứ 3 mới sửa lỗi (trừ Critical) | Thái Sơn |
| R-23 | Phát hiện nhiều lỗi phân quyền cuối tuần 4 | Chạy kiểm thử IDOR ngay từ tuần 2–3 khi xong `PermissionGuard` | Tường |
| R-TC | 4 FR của module sự kiện chưa có test case (FR-57, FR-58, FR-60, FR-63) | Bổ sung trước khi module sự kiện mở PR; ma trận truy vết ghi rõ phần thiếu | Thái Sơn |

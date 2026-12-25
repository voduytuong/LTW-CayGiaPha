# Test case: Dòng họ, gia nhập, thống kê

Phần của Người 2 gửi Người 6 gộp vào Test Plan. Chưa case nào được chạy vì tuần 1 chưa có mã. Đường dẫn theo các tệp OpenAPI, có tiền tố `/api/v1`. Dữ liệu là dữ liệu giả.

**Tài khoản:** QTV (Quản trị viên), TH (Trưởng họ A), TC (Trưởng chi 1 của họ A), TV (Thành viên họ A), TVB (Thành viên họ B), MOI (chưa thuộc dòng họ nào).

| Mã TC | Mã FR | Bước | Dữ liệu | Kết quả mong đợi |
|---|---|---|---|---|
| TC-FAM-01 | FR-12 | `POST /join-requests` | MOI, mã họ A hợp lệ, có lời nhắn | 201, yêu cầu `PENDING`; TH nhận thông báo |
| TC-FAM-02 | FR-12 | `POST /join-requests` | MOI, UUID không tồn tại | 404 `NOT_FOUND_001`, không tạo yêu cầu |
| TC-FAM-03 | FR-12 | Gửi yêu cầu lần hai khi lần một còn chờ | MOI đã có yêu cầu `PENDING` | 409 `CONFLICT_001` |
| TC-FAM-04 | FR-12 | `POST /join-requests` bằng Quản trị viên | QTV, mã họ A | 403 `PERM_001` (SRS-14) |
| TC-FAM-05 | FR-13, FR-87 | `PATCH /join-requests/{id}` khi `membership.approval_mode = FAMILY_HEAD_ONLY` | TC duyệt yêu cầu thuộc chi 1 | 403 `PERM_001`, yêu cầu vẫn `PENDING`. TH duyệt thì 200 |
| TC-FAM-06 | FR-13 | Từ chối không nhập lý do | TH, `status = REJECTED`, bỏ `rejectReason` | 400 `VALID_001`, trạng thái không đổi |
| TC-FAM-07 | FR-14 | Duyệt và gắn hồ sơ dưới 16 tuổi | TH, `personId` của người 10 tuổi | Bị từ chối, không gắn tài khoản, yêu cầu vẫn `PENDING` |
| TC-FAM-08 | FR-20 | Thêm con trai của người tổ, lần 1 chọn Lập chi, lần 2 không chọn | TH, hai người con trai | Lần 1: tạo hồ sơ và chi mới. Lần 2: chỉ tạo hồ sơ |
| TC-FAM-09 | FR-80 | `GET /dashboard/statistics` của dòng họ khác | TVB, `familyId` họ A | 403 `PERM_001`, không trả số liệu |
| TC-FAM-10 | FR-82 | `GET /dashboard/reports/members` | TH, họ A | 200, CSV UTF-8 có BOM, đọc đúng tiếng Việt, không có email, số điện thoại |

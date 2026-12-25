# Test case: Dòng họ, gia nhập, thống kê

Phần của Người 2 gửi Người 6 gộp vào Test Plan, gồm 19 case phủ FR-10 đến FR-21, FR-80 đến FR-83 và FR-87. Chưa case nào được chạy vì tuần 1 chưa có mã. Đường dẫn theo các tệp OpenAPI, có tiền tố `/api/v1`. Dữ liệu là dữ liệu giả.

**Tài khoản:** QTV (Quản trị viên), TH (Trưởng họ A), TC (Trưởng chi 1 của họ A), TV (Thành viên họ A), TVB (Thành viên họ B), MOI (chưa thuộc dòng họ nào).

| Mã TC | Mã FR | Bước | Dữ liệu | Kết quả mong đợi |
|---|---|---|---|---|
| TC-FAM-01 | FR-10 | `POST /join-requests` | MOI, mã họ A hợp lệ, có lời nhắn | 201, yêu cầu `PENDING`; TH nhận thông báo |
| TC-FAM-02 | FR-10 | `POST /join-requests` | MOI, UUID không tồn tại | 404 `NOT_FOUND_001`, không tạo yêu cầu |
| TC-FAM-03 | FR-12 | Gửi yêu cầu lần hai khi lần một còn chờ | MOI đã có yêu cầu `PENDING` | 409 `CONFLICT_001` |
| TC-FAM-04 | FR-10, FR-12 | `POST /join-requests` bằng Quản trị viên | QTV, mã họ A | 403 `PERM_001` (SRS-14) |
| TC-FAM-05 | FR-11, FR-87 | `PATCH /join-requests/{id}` khi `membership.approval_mode = FAMILY_HEAD_ONLY` | TC duyệt yêu cầu thuộc chi 1 | 403 `PERM_001`, yêu cầu vẫn `PENDING`. TH duyệt thì 200 |
| TC-FAM-06 | FR-11 | Từ chối không nhập lý do | TH, `status = REJECTED`, bỏ `rejectReason` | 400 `VALID_001`, trạng thái không đổi |
| TC-FAM-07 | FR-13 | Duyệt và gắn hồ sơ dưới 16 tuổi | TH, `personId` của người 10 tuổi | 400 `VALID_001`, không gắn tài khoản, yêu cầu vẫn `PENDING` |
| TC-FAM-08 | FR-20 | `POST /persons/{id}/relatives` thêm con trai của người tổ, lần 1 chọn Lập chi, lần 2 không chọn | TH, hai người con trai | 201. Lần 1: tạo hồ sơ và chi "Chi N", người con là người lập chi. Lần 2: chỉ tạo hồ sơ |
| TC-FAM-09 | FR-80 | `GET /dashboard/statistics` của dòng họ khác | TVB, `familyId` họ A | 403 `PERM_001`, không trả số liệu |
| TC-FAM-10 | FR-82 | `GET /dashboard/reports/members` | TH, họ A | 200, CSV UTF-8 có BOM, đọc đúng tiếng Việt, không có email, số điện thoại |
| TC-FAM-11 | FR-14 | `PATCH /families/{id}/accounts/{userId}/role` thành `BRANCH_ADMIN` cho chi 1, sau đó TV mở danh sách yêu cầu gia nhập mà không đăng nhập lại | TH; `userId` của TV, `branchId` chi 1 | 200; yêu cầu kế tiếp của TV đã có quyền Trưởng chi 1, vẫn bị 403 `PERM_001` với chi 2; có nhật ký |
| TC-FAM-12 | FR-15 | `GET /families/{id}/accounts` | TH, rồi TV | TH: 200, có vai trò, chi, hồ sơ đã gắn. TV: 403 `PERM_001` |
| TC-FAM-13 | FR-16 | `POST /families` | MOI, tên 150 ký tự; lặp lại với tên 151 ký tự bằng tài khoản mới khác | 150: 201, MOI thành Trưởng họ. 151: 400 `VALID_001` |
| TC-FAM-14 | FR-17 | `DELETE /families/{id}` | TH xóa họ A; QTV xóa họ A còn thành viên; QTV xóa một họ không còn thành viên | TH: 403 `PERM_001`. QTV lần đầu: 409 `CONFLICT_001`. QTV lần sau: 200, xóa mềm |
| TC-FAM-15 | FR-18 | `PATCH /branches/{id}` đặt chi con làm chi cha của chi 1; `DELETE /branches/{id}` với chi còn thành viên | TH, chi 1 có chi con 1.1 | Cả hai lần đều 409 `CONFLICT_001`, dữ liệu không đổi |
| TC-FAM-16 | FR-19 | Dùng mã chi 1 để `POST /join-requests` | MOI, `joinCode` là id của chi 1 | 201, `branchId` là chi 1; TC và TH đều thấy yêu cầu, Trưởng chi 2 không thấy |
| TC-FAM-17 | FR-21 | Xem trưởng chi khi người lập chi đã mất, sau đó TH chọn tay người khác, rồi bỏ chọn | Chi 1: người lập chi đã mất, có hai con trai | Mặc định là con trai cả; chọn tay thì hiện người được chọn; bỏ chọn thì về con trai cả |
| TC-FAM-18 | FR-81 | `GET /dashboard/statistics` | TH; họ A có bài viết trong 10 tuần, 7 sự kiện sắp tới | 200, `postsByWeek` chỉ 8 tuần gần nhất, `upcomingEvents` tối đa 5 |
| TC-FAM-19 | FR-83 | `GET /dashboard/reports/{type}/pdf` với `genealogy`, `community`, `events` và một giá trị sai | TH, họ A | Ba loại đầu: 200, PDF đọc đúng dấu tiếng Việt, không có thông tin liên hệ. Giá trị sai: 400 `VALID_001` |

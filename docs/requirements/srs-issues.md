# Vấn đề cần chốt trong SRS

Ghi lại chỗ SRS thiếu hoặc mâu thuẫn. Không ai tự sửa SRS: nhóm chốt ở buổi rà soát chéo Thứ 5, 24/12, rồi ghi kết quả vào cột cuối.

Trong lúc chờ, các sơ đồ của Người 1 vẽ theo cột "Đề xuất", trừ chỗ ghi "chưa vẽ". Nhóm chốt khác thì sửa lại sơ đồ nêu trong cột "Ảnh hưởng".

**Thêm vấn đề mới:** lấy số tiếp theo, ghi rõ mục SRS, cách hiểu đang dùng và tên người nêu.

## Cần chốt trước khi viết mã

| Mã | Mục SRS | Vấn đề | Đề xuất | Ảnh hưởng | Người nêu | Kết quả |
|---|---|---|---|---|---|---|
| SRS-01 | FR-88, Bảng 7.2 | Quản trị viên đầu tiên chỉ có email và mật khẩu từ biến môi trường, nhưng `users.full_name` và `date_of_birth` bắt buộc có giá trị. | Điền giá trị giữ chỗ ("Quản trị hệ thống", 2000-01-01), sau đó tự sửa ở trang hồ sơ. | `erd-account`, bước khởi tạo Quản trị viên | Người 1 | Chờ chốt |
| SRS-02 | FR-07, FR-88 | Chỉ có một Quản trị viên mà người này quên mật khẩu, lại không thuộc dòng họ nào, thì không ai cấp mã được. | Luôn có ít nhất 2 Quản trị viên. Trường hợp khẩn cấp thì chạy lệnh đặt lại trên máy chủ, ghi cách làm vào hướng dẫn triển khai. | `act-reset-password` | Người 1 | Chờ chốt |
| SRS-03 | FR-06, NFR-19, mục 5.1 | "Theo IP và email" chưa rõ là đếm theo cặp hay đếm riêng từng cái. Mục 5.1 đặt giới hạn ở bộ lọc, trong khi email nằm trong thân yêu cầu. | Đếm theo cặp (IP, email) trong `AuthService`. `RateLimitFilter` chỉ lo phần theo IP của làm mới token. | `act-login`, `seq-login`, `seq-refresh-token` | Người 1 | Chờ chốt |
| SRS-04 | FR-06, NFR-21 | Lần đăng nhập "bị chặn" là do vượt giới hạn hay do tài khoản bị khóa? | Cả hai ghi `LOGIN_BLOCKED`, lý do ghi trong `audit_log.detail`. | `act-login`, `seq-login` | Người 1 | Chờ chốt |
| SRS-05 | FR-07, Bảng 5.4 | Chưa có mã lỗi cho mã đặt lại sai, hết hạn hoặc đã hủy; chưa nêu thuật toán băm mã; chưa giới hạn tần suất gửi. | Trả 400 `VALID_001` với một câu báo chung. Băm bằng BCrypt. Giới hạn như đăng nhập. | `act-reset-password` (chưa vẽ bước giới hạn tần suất), `auth.yaml` | Người 1 | Chờ chốt |
| SRS-06 | Mục 5.5, Bảng 5.4, UC08 | Repository luôn lọc theo `family_id` nên không phân biệt được "không tồn tại" (`NOT_FOUND_001`) với "thuộc dòng họ khác" (`PERM_001`). | Giữ `PERM_001` theo Bảng 5.4: khi không tìm thấy, kiểm tra thêm một lần xem `id` có ở dòng họ khác không. Cách khác đơn giản hơn: luôn trả 404. Cả nhóm phải dùng cùng một cách. | `seq-check-permission`, kiểm thử NFR-17 của mọi module | Người 1 | Chờ chốt |
| SRS-07 | FR-08 | Chưa nói Quản trị viên và API không thuộc dòng họ (hồ sơ cá nhân, xin gia nhập) có bỏ qua bước kiểm tra dòng họ hay không. Danh sách API công khai thiếu kiểm tra sức khỏe và `/swagger/`. | Bỏ qua bước 3 và 4 cho hai trường hợp này; thao tác của Quản trị viên vẫn ghi nhật ký. Thêm hai đường dẫn vào danh sách công khai. | `seq-check-permission`, `SecurityConfig` | Người 1 | Chờ chốt |
| SRS-08 | FR-84, FR-87 | Chưa nói tài khoản bị khóa vì "Đã mất" hoặc đã được thay bằng tài khoản khác có mở khóa lại được không. | Quản trị viên mở được nếu báo nhầm, sau khi hồ sơ đã được sửa lại. | `state-user` (chưa vẽ điều kiện mở khóa này) | Người 1 | Chờ chốt |
| SRS-09 | FR-87 | "Chế độ duyệt thành viên" là khóa cấu hình nhưng không nêu các giá trị và tác dụng của từng giá trị. | Người 2 đề xuất danh sách giá trị khi làm luồng gia nhập. | `system_config`, UC gia nhập, `auth.yaml`, wireframe `admin-configs` | Người 1 | Chờ chốt |
| SRS-17 | FR-84, mục 2.10 | FR-84 chỉ cho gán vai trò Thành viên hoặc Trưởng chi. Theo mục 2.10, Trưởng họ cũng là `BRANCH_ADMIN` nhưng không gắn chi, nên gán `BRANCH_ADMIN` mà bỏ trống chi chính là bổ nhiệm Trưởng họ. | Cho phép, và hiện rõ "Trưởng họ" trên hộp thoại trước khi lưu. Cách khác: bắt buộc chọn chi, Trưởng họ chỉ đổi qua luồng chuyển quyền của dòng họ. | `auth.yaml` (`PUT /admin/users/{id}/membership`), wireframe `admin-users`, Người 2 | Người 1 | Chờ chốt |
| SRS-18 | FR-12, FR-84 | Chưa nói có được cấp vai trò Quản trị viên cho tài khoản đang thuộc hoặc đang chờ vào một dòng họ hay không, trong khi Quản trị viên không thuộc dòng họ nào. | Từ chối bằng 409 `CONFLICT_001` cho đến khi tài khoản rời dòng họ hoặc hủy yêu cầu. | `auth.yaml` (`PUT /admin/users/{id}/roles/SYSTEM_ADMIN`), Người 2 | Người 1 | Chờ chốt |

## Cần thống nhất cách ghi

| Mã | Mục SRS | Vấn đề | Đề xuất | Ảnh hưởng | Người nêu | Kết quả |
|---|---|---|---|---|---|---|
| SRS-10 | Mục 5.6 | Không nêu mã HTTP khi tạo mới thành công. | Trả 201 cho mọi API tạo mới. | `act-register`, 4 tệp OpenAPI | Người 1 | Chờ chốt |
| SRS-11 | Mục 7.3 | Mọi bảng có đủ cột chuẩn, nhưng `audit_log` chỉ thêm nên không dùng đến `updated_at`, `updated_by`, `deleted_at`. | `audit_log` chỉ giữ `id` và `created_at`; người thực hiện là `actor_user_id`. | `erd-account`, `V1__auth.sql` | Người 1 | Chờ chốt |
| SRS-12 | Hình 6.1, UC22, Bảng 2.11 | Hình 6.1 gộp Trưởng chi và Trưởng họ thành một tác nhân, nhưng UC22 và Bảng 2.11 chỉ cho Trưởng họ (và Quản trị viên) bổ nhiệm trưởng chi, cấp mã đặt lại mật khẩu. | Sơ đồ use case chi tiết tách Trưởng chi và Trưởng họ thành hai tác nhân ở chỗ quyền khác nhau. | `uc-account`, use case của Người 2 | Người 1 | Chờ chốt |
| SRS-13 | Hình 5.1, Bảng 5.2, Bảng 5.3 | Hình 5.1 có module `admin`, hai bảng thì không. | Không tạo module `admin`; phần quản trị nằm trong `auth`. | `component` | Người 1 | Chờ chốt |
| SRS-14 | Hình 6.1, Bảng 2.11, FR-12 | Theo quan hệ kế thừa ở Hình 6.1, Thành viên, Trưởng họ và Quản trị viên cũng làm được "Xin gia nhập dòng họ", trong khi Bảng 2.11 chỉ cho người chưa xác minh. | Giữ Hình 6.1, ghi tiền điều kiện vào UC gia nhập: "chưa thuộc dòng họ nào và không phải Quản trị viên". | Use case của Người 2 | Người 1 | Chờ chốt |
| SRS-15 | Mục 7.2, NFR-24 | `users` có `deleted_at` nhưng không có yêu cầu nào về xóa tài khoản. | Phiên bản này không làm xóa tài khoản; ghi vào phần hạn chế của báo cáo. Hỏi giảng viên về yêu cầu của NFR-24. | `state-user`, báo cáo | Người 1 | Chờ chốt |
| SRS-16 | Bảng 5.2 | Bảng 5.2 không liệt kê `frontend/assets/js/core/lunar-date.js`, nhưng bảng phân công tuần 3 giao Người 5 làm ô nhập ngày âm lịch trong tệp này (FR-60) để Người 3 và 4 dùng chung. | Giữ tệp, bổ sung vào Bảng 5.2 khi cập nhật bản SRS nộp cuối kỳ. | `component`, biểu mẫu có ngày âm lịch của Người 3, 4, 5 | Người 1 | Chờ chốt |

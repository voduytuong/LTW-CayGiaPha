# Test case: Tài khoản, xác thực, quản trị

Phần của Người 1 gửi Người 6 gộp vào Test Plan bản 0.1. Phủ đủ 14 yêu cầu: FR-01 đến FR-09, FR-78, FR-79, FR-84, FR-87, FR-88. Chưa case nào được chạy vì tuần 1 chưa có mã.

Đường dẫn và mã lỗi lấy theo [auth.yaml](../openapi/auth.yaml), có tiền tố `/api/v1`. Dữ liệu là dữ liệu giả.

**Chuẩn bị trước khi chạy**

| Ký hiệu | Tài khoản |
|---|---|
| QTV1, QTV2 | Hai Quản trị viên đang hoạt động |
| TH | Trưởng họ của dòng họ A |
| TV | Thành viên của dòng họ A, có email `nguyen.van.an@example.com` |
| TVB | Thành viên của dòng họ B |
| MOI | Tài khoản chưa thuộc dòng họ nào |

"Mật khẩu đúng" là mật khẩu kiểm thử của từng tài khoản, ghi trong tệp nội bộ của nhóm.

## Đăng ký, đăng nhập, phiên

| Mã TC | Mã FR | Bước | Dữ liệu | Kết quả mong đợi |
|---|---|---|---|---|
| TC-AUTH-01 | FR-01 | Mở `register.html`, nhập đủ trường bắt buộc, đồng ý điều khoản, bấm Đăng ký | Email `" Le.Van.Cuong@Example.com "`, đủ 16 tuổi, bỏ trống số điện thoại | 201. Email lưu thành `le.van.cuong@example.com`. Mở `login.html`. Đăng nhập được và chưa thuộc dòng họ nào |
| TC-AUTH-02 | FR-01 | Đăng ký bằng email đã có, viết khác chữ hoa | `NGUYEN.VAN.AN@example.com` | 409 `CONFLICT_001`, lỗi hiện dưới ô Email, không tạo tài khoản |
| TC-AUTH-03 | FR-01 | Đăng ký hai lần, chỉ khác ngày sinh | Lần 1: ngày sinh còn thiếu 1 ngày mới đủ 16 tuổi. Lần 2: hôm nay vừa đủ 16 tuổi | Lần 1: 400 `VALID_001`, lỗi ở ô Ngày sinh. Lần 2: 201 |
| TC-AUTH-04 | FR-01 | Đăng ký bốn lần, chỉ khác độ dài mật khẩu | 7, 8, 72 và 73 ký tự | 7 và 73 ký tự: 400 `VALID_001`. 8 và 72 ký tự: 201 |
| TC-AUTH-05 | FR-02 | Đăng nhập bằng TV | Email và mật khẩu đúng | 200, có access token hạn 15 phút và refresh token hạn 7 ngày |
| TC-AUTH-06 | FR-02 | Đăng nhập hai lần: lần 1 sai mật khẩu, lần 2 dùng email không tồn tại | TV với mật khẩu sai; `khong.co@example.com` | Cả hai: 401 `AUTH_001`, câu báo giống hệt nhau |
| TC-AUTH-07 | FR-06 | Trong 1 phút, gửi 6 lần đăng nhập từ cùng IP và cùng email | TV, mật khẩu sai cả 6 lần | 5 lần đầu: 401 `AUTH_001`. Lần 6: 429 `RATE_001`, có tiêu đề `Retry-After`; trang đếm ngược và khóa nút. Hết thời gian chờ thì đăng nhập đúng được |
| TC-AUTH-08 | FR-03 | Gọi `POST /auth/refresh`, sau đó gọi lại bằng refresh token cũ | Refresh token của phiên TV | Lần 1: 200, có cặp token mới. Lần 2: 401 `AUTH_002`. Trong CSDL chỉ có giá trị băm SHA-256, không có token gốc |
| TC-AUTH-09 | FR-04 | Đăng xuất rồi dùng refresh token vừa đăng xuất để làm mới | Phiên của TV | Đăng xuất: 200, trình duyệt không còn token và về `login.html`. Làm mới: 401 `AUTH_002` |
| TC-AUTH-10 | FR-08 | Gọi `GET /users/me` ba lần | Không có token; token bị sửa một ký tự; token đã quá 15 phút | Cả ba: 401 `AUTH_002`, không trả dữ liệu hồ sơ |

## Mật khẩu và hồ sơ

| Mã TC | Mã FR | Bước | Dữ liệu | Kết quả mong đợi |
|---|---|---|---|---|
| TC-AUTH-11 | FR-05 | Đăng nhập TV trên 2 trình duyệt, đổi mật khẩu ở trình duyệt 1, làm mới phiên ở trình duyệt 2 | Mật khẩu hiện tại đúng, mật khẩu mới 10 ký tự | 200. Trình duyệt 2 làm mới nhận 401 `AUTH_002` và phải đăng nhập lại. Mật khẩu cũ không dùng được nữa |
| TC-AUTH-12 | FR-05 | Đổi mật khẩu khi nhập sai mật khẩu hiện tại | Mật khẩu hiện tại sai | 400 `VALID_001`, lỗi ở ô Mật khẩu hiện tại, mật khẩu không đổi |
| TC-AUTH-13 | FR-07 | TH cấp mã cho TV; TV đặt lại mật khẩu bằng mã; TV dùng lại chính mã đó | Mã 8 ký tự còn hạn | Cấp mã: 201, mã chỉ hiện một lần. Đặt lại: 200, mọi phiên cũ bị thu hồi. Dùng lại mã: 400 `VALID_001` |
| TC-AUTH-14 | FR-07 | Nhập sai mã 5 lần, giãn cách để không vượt giới hạn tần suất, rồi nhập mã đúng | Mã còn hạn của TV | Cả 6 lần: 400 `VALID_001` cùng một câu báo. Mã đã bị hủy sau lần sai thứ 5 |
| TC-AUTH-15 | FR-07 | Đặt lại mật khẩu bằng mã đã cấp hơn 30 phút | Mã đúng, `expires_at` đã qua | 400 `VALID_001`, mật khẩu không đổi |
| TC-AUTH-16 | FR-07, FR-08 | TH gọi API cấp mã cho TVB | `id` của TVB (dòng họ B) | 403 `PERM_001`, không tạo mã. Kết quả chờ chốt ở SRS-06 |
| TC-AUTH-17 | FR-09 | Sửa họ tên, số điện thoại; sau đó sửa ngày sinh thành người 15 tuổi | Tài khoản TV | Lần 1: 200, thanh trên cùng hiện tên mới. Lần 2: 400 `VALID_001`, giữ ngày sinh cũ. Ô Email không sửa được |

## Quản trị

| Mã TC | Mã FR | Bước | Dữ liệu | Kết quả mong đợi |
|---|---|---|---|---|
| TC-AUTH-18 | FR-84 | QTV1 khóa TV khi TV đang mở trang; TV bấm sang trang khác | Lý do "Kiểm thử khóa" | 200. Yêu cầu tiếp theo của TV nhận 403 `AUTH_003`, về trang đăng nhập; đăng nhập lại cũng nhận `AUTH_003` |
| TC-AUTH-19 | FR-84 | QTV1 khóa TV nhưng bỏ trống lý do | Lý do rỗng | 400 `VALID_001`, TV vẫn đang hoạt động |
| TC-AUTH-20 | FR-84 | QTV1 gọi API khóa chính mình, rồi gọi API thu quyền của chính mình | `id` của QTV1 | Cả hai: 409 `CONFLICT_001`, tài khoản không đổi |
| TC-AUTH-21 | FR-84 | QTV1 gán MOI vào dòng họ A với vai trò Trưởng chi của một chi | Dòng họ A, một chi thuộc A | 200. MOI tải lại trang thì thấy dòng họ A và vai trò Trưởng chi, không cần đăng nhập lại |
| TC-AUTH-22 | FR-08, FR-84 | TH mở `/admin/users.html` và gọi `GET /admin/users` | Token của TH | Trang chuyển đến `403.html`. API trả 403 `PERM_001` |
| TC-AUTH-23 | FR-78, FR-79 | Chạy TC-AUTH-05, 06, 07, 18, rồi QTV1 lọc nhật ký theo hành động và theo ngày | Ngày chạy kiểm thử | Có đủ dòng đăng nhập thành công, thất bại, bị chặn và khóa tài khoản, kèm người thực hiện, IP, thời điểm. Không dòng nào chứa mật khẩu, token hoặc mã đặt lại |
| TC-AUTH-24 | FR-78 | Tìm API sửa, xóa nhật ký: gọi `PUT`, `PATCH`, `DELETE` vào `/admin/audit-logs` | Token của QTV1 | Không có API nào thành công, số dòng nhật ký không giảm |
| TC-AUTH-25 | FR-87 | QTV1 đổi dung lượng ảnh tối đa từ 5 xuống 4 MB, chờ 1 phút, TV tải ảnh 4,5 MB | `upload.max_image_mb = 4` | Lưu: 200. Ảnh 4,5 MB bị từ chối mà không cần khởi động lại hệ thống |
| TC-AUTH-26 | FR-87 | QTV1 gửi một lần hai giá trị, một đúng một sai | `app.name` hợp lệ, `upload.max_image_mb = 12` | 400 `VALID_001`, cả hai khóa giữ giá trị cũ |
| TC-AUTH-27 | FR-88 | Khởi động với CSDL trống và đủ biến môi trường; khởi động lại lần nữa | Email, mật khẩu Quản trị viên trong `.env` | Lần 1: có đúng một Quản trị viên, đăng nhập được. Lần 2: không tạo thêm |
| TC-AUTH-28 | FR-88 | Tìm mật khẩu Quản trị viên trong mã nguồn và migration | Toàn bộ kho mã nguồn | Không có mật khẩu mặc định; `.env` không nằm trong Git |

## Truy vết

| Mã FR | Test case |
|---|---|
| FR-01 | TC-AUTH-01 đến 04 |
| FR-02 | TC-AUTH-05, 06 |
| FR-03 | TC-AUTH-08 |
| FR-04 | TC-AUTH-09 |
| FR-05 | TC-AUTH-11, 12 |
| FR-06 | TC-AUTH-07 |
| FR-07 | TC-AUTH-13 đến 16 |
| FR-08 | TC-AUTH-10, 16, 22 |
| FR-09 | TC-AUTH-17 |
| FR-78 | TC-AUTH-23, 24 |
| FR-79 | TC-AUTH-23 |
| FR-84 | TC-AUTH-18 đến 22 |
| FR-87 | TC-AUTH-25, 26 |
| FR-88 | TC-AUTH-27, 28 |

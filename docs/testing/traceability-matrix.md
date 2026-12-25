# Ma trận truy vết yêu cầu (FR ↔ Test Case)

- **Phiên bản:** 0.3, ngày 25/12/2026
- **Người tổng hợp:** Thái Sơn (Người 6)
- **Nguồn:** [test-cases-auth.md](test-cases-auth.md) (Duy Tường, 28 ca), [test-cases-family.md](test-cases-family.md) (Quân, 19 ca), [test-cases-persons.md](test-cases-persons.md) (Minh Hiếu, 10 ca), [test-cases-tree.md](test-cases-tree.md) (Khôi, 10 ca), [test-cases-nguoi5.xlsx](test-cases-nguoi5.xlsx) (Thùy Dương, 10 ca), [test-cases-community.md](test-cases-community.md) (Thái Sơn, 13 ca). Tên chức năng và mức ưu tiên lấy theo SRS chương 2.

**Kết quả:** 90 test case phủ 84/88 FR (95.5%). Đủ 41/41 FR ưu tiên Cao. Chưa có test case: FR-57 (Ảnh sự kiện, ưu tiên Thấp), FR-58 (Nhắc lịch tự động, ưu tiên Trung bình), FR-60 (Nhập ngày theo âm lịch, ưu tiên Trung bình), FR-63 (Lịch tháng âm dương, ưu tiên Trung bình); Thùy Dương bổ sung khi làm module sự kiện.

## 1. Độ phủ theo nhóm chức năng

| Nhóm chức năng | Phụ trách | Phạm vi FR | Tổng FR | Số test case | FR đã có test case | FR còn thiếu |
|---|---|---|---|---|---|---|
| Tài khoản, xác thực, quản trị | Duy Tường | FR-01–09, FR-78, FR-79, FR-84, FR-87, FR-88 | 14 | 28 | 14 | Không |
| Dòng họ, chi họ, gia nhập, thống kê | Quân | FR-10–21, FR-80–83 | 16 | 19 | 16 | Không |
| Thành viên, quan hệ, báo mất, danh bạ, di sản | Minh Hiếu | FR-22–31, FR-44–53 | 20 | 10 | 20 | Không |
| Cây gia phả tương tác, tra cứu xưng hô | Khôi | FR-32–43 | 12 | 10 | 12 | Không |
| Sự kiện, lịch âm, ngày giỗ, sao lưu | Thùy Dương | FR-54–64, FR-86 | 12 | 10 | 8 | FR-57, FR-58, FR-60, FR-63 |
| Bảng tin, thông báo tức thời, kiểm duyệt, tải tệp | Thái Sơn | FR-65–77, FR-85 | 14 | 13 | 14 | Không |
| **Tổng cộng** | | FR-01 đến FR-88 | **88** | **90** | **84** | **4** |

## 2. Chi tiết từng FR

### Tài khoản, xác thực, quản trị (Duy Tường)

| Mã FR | Chức năng | Ưu tiên | Test case |
|---|---|---|---|
| FR-01 | Đăng ký tài khoản | Cao | TC-AUTH-01, TC-AUTH-02, TC-AUTH-03, TC-AUTH-04 |
| FR-02 | Đăng nhập | Cao | TC-AUTH-05, TC-AUTH-06 |
| FR-03 | Làm mới phiên đăng nhập | Cao | TC-AUTH-08 |
| FR-04 | Đăng xuất | Cao | TC-AUTH-09 |
| FR-05 | Đổi mật khẩu | Cao | TC-AUTH-11, TC-AUTH-12 |
| FR-06 | Giới hạn đăng nhập sai | Cao | TC-AUTH-07 |
| FR-07 | Đặt lại mật khẩu bằng mã | Trung bình | TC-AUTH-13, TC-AUTH-14, TC-AUTH-15, TC-AUTH-16 |
| FR-08 | Kiểm tra quyền truy cập | Cao | TC-AUTH-10, TC-AUTH-16, TC-AUTH-22 |
| FR-09 | Hồ sơ cá nhân | Cao | TC-AUTH-17 |
| FR-78 | Ghi nhật ký kiểm toán | Cao | TC-AUTH-23, TC-AUTH-24, TC-H-06 |
| FR-79 | Xem nhật ký kiểm toán | Trung bình | TC-AUTH-23 |
| FR-84 | Quản lý người dùng | Cao | TC-AUTH-18, TC-AUTH-19, TC-AUTH-20, TC-AUTH-21, TC-AUTH-22 |
| FR-87 | Cấu hình hệ thống | Thấp | TC-AUTH-25, TC-AUTH-26, TC-FAM-05 |
| FR-88 | Quản trị viên đầu tiên | Cao | TC-AUTH-27, TC-AUTH-28 |

### Dòng họ, chi họ, gia nhập, thống kê (Quân)

| Mã FR | Chức năng | Ưu tiên | Test case |
|---|---|---|---|
| FR-10 | Xin gia nhập dòng họ | Cao | TC-FAM-01, TC-FAM-02, TC-FAM-04 |
| FR-11 | Duyệt hoặc từ chối gia nhập | Cao | TC-FAM-05, TC-FAM-06 |
| FR-12 | Một tài khoản một dòng họ | Cao | TC-FAM-03, TC-FAM-04 |
| FR-13 | Gắn và thay tài khoản cho hồ sơ | Trung bình | TC-FAM-07 |
| FR-14 | Bổ nhiệm, thu quyền trưởng chi | Cao | TC-FAM-11 |
| FR-15 | Danh sách tài khoản dòng họ | Trung bình | TC-FAM-12 |
| FR-16 | Tạo dòng họ | Cao | TC-FAM-13 |
| FR-17 | Sửa, xóa dòng họ | Cao | TC-FAM-14 |
| FR-18 | Quản lý chi họ | Cao | TC-FAM-15 |
| FR-19 | Mã dòng họ, mã chi | Cao | TC-FAM-16 |
| FR-20 | Lập chi tự động | Trung bình | TC-FAM-08, TC-H-09, TC-COM-09 |
| FR-21 | Trưởng chi theo dòng | Trung bình | TC-FAM-17 |
| FR-80 | Thống kê dòng họ | Trung bình | TC-FAM-09 |
| FR-81 | Thống kê hoạt động | Thấp | TC-FAM-18 |
| FR-82 | Xuất CSV | Trung bình | TC-FAM-10 |
| FR-83 | Xuất báo cáo PDF | Trung bình | TC-FAM-19 |

### Thành viên, quan hệ, báo mất, danh bạ, di sản (Minh Hiếu)

| Mã FR | Chức năng | Ưu tiên | Test case |
|---|---|---|---|
| FR-22 | Thêm thành viên | Cao | TC-H-01 |
| FR-23 | Sửa thông tin thành viên | Cao | TC-H-01, TC-H-06 |
| FR-24 | Xóa thành viên | Cao | TC-H-02 |
| FR-25 | Hồ sơ chi tiết | Cao | TC-H-02, TC-H-08 |
| FR-26 | Danh sách thành viên | Cao | TC-H-02 |
| FR-27 | Quan hệ cha mẹ - con | Cao | TC-H-03, TC-H-04, TC-H-06 |
| FR-28 | Hôn nhân | Cao | TC-H-05 |
| FR-29 | Đánh dấu đã mất | Cao | TC-H-06 |
| FR-30 | Con ruột báo mất | Trung bình | TC-H-07 |
| FR-31 | Tính đời tự động | Cao | TC-H-03, TC-H-05 |
| FR-44 | Tìm kiếm không dấu | Cao | TC-H-02 |
| FR-45 | Danh bạ thành viên | Trung bình | TC-H-02 |
| FR-46 | Hồ sơ nghề nghiệp | Trung bình | TC-H-08 |
| FR-47 | Hồ sơ học vấn | Trung bình | TC-H-08 |
| FR-48 | Lọc theo nghề nghiệp, nơi ở, đời | Trung bình | TC-H-02 |
| FR-49 | Tài liệu lịch sử | Trung bình | TC-H-09 |
| FR-50 | Câu chuyện gia đình | Trung bình | TC-H-09 |
| FR-51 | Thư viện ảnh | Trung bình | TC-H-09 |
| FR-52 | Người tiêu biểu | Thấp | TC-H-10 |
| FR-53 | Kho lưu trữ số | Thấp | TC-H-10 |

### Cây gia phả tương tác, tra cứu xưng hô (Khôi)

| Mã FR | Chức năng | Ưu tiên | Test case |
|---|---|---|---|
| FR-32 | Hiển thị cây gia phả | Cao | TC-TREE-01 |
| FR-33 | Phóng to, thu nhỏ, kéo | Cao | TC-TREE-02 |
| FR-34 | Mở rộng, thu gọn nhánh | Cao | TC-TREE-03 |
| FR-35 | Đặt vợ chồng cạnh nhau | Cao | TC-TREE-04 |
| FR-36 | Bảng thông tin bên cạnh | Cao | TC-TREE-05 |
| FR-37 | Thêm người thân trên cây | Cao | TC-TREE-05, TC-TREE-06 |
| FR-38 | Tìm người trên cây | Trung bình | TC-TREE-07 |
| FR-39 | Đánh dấu "Tôi" | Thấp | TC-TREE-07 |
| FR-40 | Tra cứu "A là gì của B" | Cao | TC-TREE-08 |
| FR-41 | Gọi tên theo văn hóa Việt | Cao | TC-TREE-08 |
| FR-42 | Hiển thị đường quan hệ | Trung bình | TC-TREE-09 |
| FR-43 | Trường hợp không xác định | Trung bình | TC-TREE-10 |

### Sự kiện, lịch âm, ngày giỗ, sao lưu (Thùy Dương)

| Mã FR | Chức năng | Ưu tiên | Test case |
|---|---|---|---|
| FR-54 | Tạo, sửa, xóa sự kiện | Trung bình | TC-EVT-01, TC-EVT-02, TC-EVT-04 |
| FR-55 | Đăng ký tham dự | Trung bình | TC-EVT-03 |
| FR-56 | Người tham dự, điểm danh | Trung bình | TC-EVT-05 |
| FR-57 | Ảnh sự kiện | Thấp | **Chưa có** |
| FR-58 | Nhắc lịch tự động | Trung bình | **Chưa có** |
| FR-59 | Quy đổi âm - dương lịch | Cao | TC-CAL-06 |
| FR-60 | Nhập ngày theo âm lịch | Trung bình | **Chưa có** |
| FR-61 | Ngày giỗ âm lịch | Cao | TC-CAL-07, TC-CAL-08 |
| FR-62 | Lịch giỗ dòng họ | Cao | TC-CAL-07, TC-CAL-08 |
| FR-63 | Lịch tháng âm dương | Trung bình | **Chưa có** |
| FR-64 | Tự tạo sự kiện giỗ | Trung bình | TC-CAL-09 |
| FR-86 | Sao lưu, khôi phục | Trung bình | TC-BAK-10 |

### Bảng tin, thông báo tức thời, kiểm duyệt, tải tệp (Thái Sơn)

| Mã FR | Chức năng | Ưu tiên | Test case |
|---|---|---|---|
| FR-65 | Đăng bài | Trung bình | TC-COM-01, TC-COM-02, TC-COM-09 |
| FR-66 | Chọn người xem bài | Trung bình | TC-COM-01 |
| FR-67 | Bình luận | Trung bình | TC-COM-03 |
| FR-68 | Cảm xúc | Thấp | TC-COM-04 |
| FR-69 | Thông báo dòng họ | Trung bình | TC-COM-05 |
| FR-70 | Báo cáo vi phạm | Trung bình | TC-COM-10 |
| FR-71 | Chuông thông báo | Trung bình | TC-COM-06 |
| FR-72 | Các loại thông báo | Trung bình | TC-COM-03, TC-COM-06 |
| FR-73 | Thông báo tức thời | Cao | TC-COM-07 |
| FR-74 | Kết nối lại và gửi bù | Trung bình | TC-COM-08 |
| FR-75 | Cập nhật tức thời khác | Trung bình | TC-COM-13 |
| FR-76 | Xử lý báo cáo vi phạm | Trung bình | TC-COM-11, TC-COM-12 |
| FR-77 | Gỡ nội dung trong phạm vi | Trung bình | TC-COM-11, TC-COM-12 |
| FR-85 | Kiểm duyệt toàn hệ thống | Trung bình | TC-COM-11, TC-COM-12 |

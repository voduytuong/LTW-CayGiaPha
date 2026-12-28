# Kế hoạch dự án 5 tuần

Dự án website cây gia phả của Nhóm 2, từ Thứ 2 21/12/2026 đến Chủ nhật 24/01/2027. Bản này lập ngày 23/12/2026, đổi lịch tuần 2 ngày 27/12/2026; Người 1 (Tường) cập nhật vào buổi họp cuối mỗi tuần.

Kế hoạch gồm: [mục tiêu](#1-mục-tiêu-và-phạm-vi), [mốc 5 tuần](#2-mốc-5-tuần), [việc của từng người](#3-việc-của-từng-người), [việc chặn người khác](#4-việc-chặn-người-khác), [chức năng được lùi](#5-chức-năng-được-lùi-khi-trễ), [cách theo dõi](#6-cách-theo-dõi) và [sổ rủi ro](#7-sổ-rủi-ro).

Cách đặt tên, quy trình nhánh và PR nằm ở [CONTRIBUTING.md](../../CONTRIBUTING.md), không nhắc lại ở đây.

## 1. Mục tiêu và phạm vi

Dự án xong khi đạt đủ năm điều:

1. `docker compose up -d --build` trên máy sạch chạy được toàn bộ hệ thống.
2. Đủ 88 yêu cầu chức năng (FR-01 đến FR-88), hoặc chức năng nào thiếu thì có lý do ghi trong báo cáo. Mọi FR đều có test case và kết quả.
3. Không còn lỗi mức Nghiêm trọng và Cao.
4. Sơ đồ và tài liệu khớp với sản phẩm thật; đủ [bộ sản phẩm nộp](#8-bộ-sản-phẩm-nộp).
5. Đã tổng duyệt 2 lần, mỗi người trả lời được câu hỏi về phần mình làm.

Từ 22:00 Chủ nhật 17/01 nhóm không thêm chức năng mới.

## 2. Mốc 5 tuần

| Tuần | Thời gian | Kết quả phải chạy được cuối tuần | Tag trên `main` |
|---|---|---|---|
| 1 | 21/12 – 24/12/2026 | Đủ sơ đồ UML, ERD 28 bảng, wireframe, 4 tệp OpenAPI hợp lệ, Test Plan 0.1 | `docs-w1`, Thứ 5 24/12 |
| 2 | 27/12 – 31/12/2026 | Đăng ký → đăng nhập → tạo dòng họ → thêm thành viên → xem cây 3 đời, chạy bằng một lệnh | `w2`, Thứ 5 31/12 |
| 3 | 04/01 – 10/01/2027 | Xin gia nhập → được duyệt → nhận thông báo ngay → thêm người thân trên cây → báo mất → ngày giỗ hiện trên lịch | `w3`, Chủ nhật 10/01 |
| 4 | 11/01 – 17/01/2027 | Đủ 88 yêu cầu chức năng, đóng băng chức năng | `v0.9`, Chủ nhật 17/01, 22:00 |
| 5 | 18/01 – 24/01/2027 | Hết lỗi Nghiêm trọng và Cao, đủ tài liệu, sẵn sàng bảo vệ | `v1.0-rc1`, Thứ 5 21/01, 22:00; `v1.0`, Thứ 7 23/01, 22:00 |

Các mốc phải kiểm tra trong tuần:

| Tuần | Thời điểm | Mốc | Người kiểm tra |
|---|---|---|---|
| 1 | Thứ 3 22:00 | Mọi phần ERD đã gửi Người 2; xong activity, sequence, state, component, deployment | Người 1, 2 |
| 1 | Thứ 4 22:00 | ERD đủ 28 bảng; 4 tệp YAML hợp lệ; wireframe và class đã mở PR | Người 2, 4, 6 |
| 1 | Thứ 5 20:00 | Họp rà soát chéo 60 phút, chốt [danh sách vấn đề SRS](../requirements/srs-issues.md) | Cả nhóm |
| 2 | Thứ 2 22:00 | Khung backend, bộ giao diện chung, migration V1 đến V5 đã gộp; CI xanh | Người 1, 4 |
| 2 | Thứ 3 22:00 | Có dữ liệu mẫu trên `main`; đăng ký, đăng nhập chạy được bằng Postman | Người 2 |
| 2 | Thứ 4 22:00 | Xong `PermissionGuard`, `/media`, API thành viên, API cây, đổi ngày âm dương | Người 1 |
| 3 | Thứ 4 22:00 | `RelationCommand`, tính đời, `AnniversaryCommand`, khung bộ lập lịch đã gộp | Người 3 |
| 3 | Thứ 5 22:00 | Thêm người thân qua API; thông báo tức thời chạy trên trang thật | Người 6 |
| 4 | Thứ 4 22:00 | Họp giữa tuần 15 phút: chức năng ưu tiên Thấp nào phải lùi | Người 1 |
| 4 | Thứ 6 22:00 | Mọi API của 88 FR đã gộp vào `main` | Người 1 |
| 4 | Thứ 7 22:00 | Mọi trang hoàn chỉnh; có báo cáo ZAP và bảng kiểm tra quyền | Người 1, 4 |
| 5 | Thứ 2 22:00 | Xong kiểm thử chéo vòng 1 | Người 6 |
| 5 | Thứ 4 22:00 | Hết lỗi Nghiêm trọng và Cao; chốt giao diện | Người 4, 6 |
| 5 | Thứ 6 22:00 | Cài xong trên máy sạch; có báo cáo bản 1 và slide bản 1 | Người 1, 5 |
| 5 | Thứ 7 15:00, Chủ nhật 15:00 | Tổng duyệt lần 1, lần 2 | Cả nhóm |
| 5 | Chủ nhật 20:00 | Bộ sản phẩm nộp hoàn chỉnh | Người 1 |

## 3. Việc của từng người

Mỗi người làm trọn nhóm chức năng của mình: sơ đồ, bảng CSDL, API, giao diện, kiểm thử, tài liệu.

| Người | Nhóm chức năng | Tuần 1 | Tuần 2 | Tuần 3 | Tuần 4 | Tuần 5 |
|---|---|---|---|---|---|---|
| Người 1 (Tường) | Tài khoản, xác thực, quản trị | Sơ đồ, `auth.yaml`, quy ước | Khung backend, đăng ký, đăng nhập, token, nhật ký (FR-01 đến FR-04, FR-08, FR-78, FR-88) | Mật khẩu, hồ sơ, quản lý người dùng (FR-05 đến FR-07, FR-09, FR-84) | Xem nhật ký, cấu hình, rà bảo mật (FR-79, FR-87) | Sửa lỗi, đóng gói, tổng hợp báo cáo |
| Người 2 (Quân) | Dòng họ, gia nhập, thống kê | Sơ đồ, ERD, thiết kế CSDL | Dòng họ, chi họ, mã (FR-16 đến FR-19) | Gia nhập, duyệt, vai trò (FR-10 đến FR-15) | Lập chi, trưởng chi, thống kê, xuất tệp (FR-20, FR-21, FR-80 đến FR-83) | Tối ưu CSDL, dữ liệu demo |
| Người 3 (Minh Hiếu) | Thành viên, quan hệ, danh bạ, di sản | Sơ đồ, quy tắc nghiệp vụ | Hồ sơ thành viên, tìm kiếm (FR-22 đến FR-26, FR-44) | Quan hệ, hôn nhân, báo mất (FR-27 đến FR-31, FR-46, FR-47) | Danh bạ, di sản (FR-45, FR-48 đến FR-53) | Kiểm tra quyền riêng tư, hướng dẫn sử dụng |
| Người 4 (Khôi) | Cây gia phả, xưng hô | Sơ đồ, wireframe, sitemap | Giao diện chung, vẽ cây (FR-32, FR-33) | Mở nhánh, thêm người thân trên cây (FR-34 đến FR-37) | Tìm trên cây, tra cứu xưng hô (FR-38 đến FR-43) | Tối ưu cây, giao diện, slide |
| Người 5 (Thùy Dương) | Sự kiện, lịch âm, sao lưu | Sơ đồ, triển khai, dữ liệu âm lịch | Docker, CI, âm lịch, sự kiện (FR-54, FR-59) | Ngày giỗ, lịch tháng, tham dự (FR-55, FR-60 đến FR-63) | Nhắc lịch, tự tạo sự kiện giỗ, sao lưu (FR-56 đến FR-58, FR-64, FR-86) | Máy sạch, diễn tập khôi phục |
| Người 6 (Thái Sơn) | Cộng đồng, thông báo, kiểm duyệt | Sơ đồ, Test Plan | Tải tệp, bài đăng, chuông (FR-65, FR-68, FR-71) | Bình luận, thông báo tức thời (FR-66, FR-67, FR-72 đến FR-74) | Thông báo dòng họ, kiểm duyệt (FR-69, FR-70, FR-75 đến FR-77, FR-85) | Kiểm thử hồi quy, Test Report |

## 4. Việc chặn người khác

Các việc này trễ thì người khác phải đứng chờ, nên luôn làm trước việc còn lại của tuần.

| Việc | Người làm | Hạn | Ai cần |
|---|---|---|---|
| Phần ERD của từng nhóm chức năng | Mọi người có bảng | Thứ 3 22/12, 22:00 | Người 2 gộp ERD 28 bảng |
| Phần dùng chung của OpenAPI | Người 6 | Trước Thứ 4 23/12 | Người 1, 2, 3, 5 |
| 10 test case mỗi người | Cả nhóm | Thứ 5 24/12, 12:00 | Người 6 gộp Test Plan |
| Docker Compose chạy với MySQL và V1 | Người 5 | Chủ nhật 27/12 | Cả nhóm |
| Khung backend | Người 1 | Thứ 2 28/12 | Cả nhóm |
| `PermissionGuard` kiểm tra dòng họ, vai trò, phạm vi chi | Người 1 | Thứ 4 30/12, chậm nhất Thứ 2 04/01 | Mọi API từ tuần 3 |
| `NotificationCommand.create` | Người 6 | Chậm nhất Thứ 2 04/01 | Người 2 (duyệt gia nhập), Người 3 (báo mất) |
| `LunarQuery` đổi hai chiều | Người 5 | Chậm nhất Thứ 2 04/01 | Biểu mẫu ngày sinh, ngày mất âm lịch |
| `PersonQuery`, `PersonCommand` | Người 3 | Chậm nhất Thứ 2 04/01 | Cây, gia nhập, ngày giỗ |
| Quan hệ, tính đời (FR-27, FR-28, FR-31) | Người 3 | Thứ 4 06/01 | Người 2, 4, 5 |
| `realtime.js` và khung bộ lập lịch | Người 6, 5 | Chậm nhất Thứ 2 11/01 | Thông báo dòng họ, nhắc lịch, sao lưu |

## 5. Chức năng được lùi khi trễ

Tại buổi họp Thứ 4 13/01, nếu không kịp thì lùi trong nhóm ưu tiên Thấp trước:

- FR-39 Đánh dấu "Tôi" trên cây
- FR-52 Người tiêu biểu
- FR-53 Kho lưu trữ số
- FR-57 Ảnh sự kiện
- FR-81 Thống kê hoạt động
- FR-87 Cấu hình hệ thống

Riêng FR-87, các module khác đọc cấu hình qua `ConfigQuery`, nên chỉ được lùi trang quản trị; giá trị mặc định và `ConfigQuery` vẫn phải có.

Không lùi: đăng nhập và phân quyền, gia nhập, cây, xưng hô, ngày giỗ, thông báo tức thời. Đây là phần chính của buổi demo.

## 6. Cách theo dõi

- **Theo dõi việc:** theo bảng phân công của tuần và danh sách PR. Một việc chỉ tính là xong khi PR đã gộp, không phải khi viết xong.
- **Trễ hạn:** báo lên nhóm ngay khi biết sẽ trễ, kèm việc nào bị ảnh hưởng.
- **Họp cuối tuần:** chạy thử cả luồng của tuần, rà sổ rủi ro, chốt việc tuần sau. Tuần 1 và 2 họp Thứ 5 20:00, tuần 3 và 4 họp Chủ nhật 20:00.
- **Lỗi:** ghi vào GitHub Issues, có người sửa và mức độ theo bảng dưới.

| Mức | Ví dụ | Hạn sửa trong tuần 5 |
|---|---|---|
| Nghiêm trọng | Mất dữ liệu, sai quyền, lộ thông tin riêng tư, không đăng nhập được, cây sai quan hệ | Trong ngày phát hiện |
| Cao | Một chức năng chính không dùng được, lỗi 500, thông báo không tới | Trước 22:00 Thứ 4 20/01 |
| Trung bình | Sai hiển thị, thiếu câu báo lỗi, chậm | Trước 22:00 Thứ 5 21/01 |
| Thấp | Lệch vài pixel, câu chữ | Khi còn thời gian; không thì ghi vào phần hạn chế của báo cáo |

## 7. Sổ rủi ro

**Mức** xếp theo khả năng xảy ra và thiệt hại: Cao là dễ xảy ra và làm trễ cả nhóm; Vừa là làm trễ một hoặc hai người; Thấp là ít gặp hoặc xử lý được trong ngày.

**Người theo dõi** kiểm tra dấu hiệu vào mỗi buổi họp cuối tuần. Thấy dấu hiệu thì làm ngay theo cột cách xử lý và báo nhóm. Có rủi ro mới thì thêm dòng với số tiếp theo; rủi ro đã qua thì ghi "Đã đóng" kèm ngày vào cột Mức, không xóa dòng.

### Quản lý và làm việc nhóm

| Mã | Mức | Rủi ro | Dấu hiệu | Cách xử lý | Người theo dõi |
|---|---|---|---|---|---|
| R-01 | Cao | Tài liệu tuần 1 về trễ, không kịp gộp và gắn tag `docs-w1` | Tối Thứ 4 23/12 còn người chưa mở PR | Nhắn từng người ngay tối Thứ 4. Ưu tiên ERD 28 bảng và 4 tệp YAML vì tuần 2 cần ngay; phần còn lại xong trước Thứ 2 28/12 | Người 1 |
| R-02 | Cao | Khung backend trễ, cả nhóm không viết được API | 18:00 Thứ 2 28/12 dự án chưa chạy được | Người 5 vào hỗ trợ; người khác viết Service và kiểm thử đơn vị trước, chưa cần Controller | Người 1 |
| R-03 | Cao | Người 3 quá tải ở tuần 3, kéo trễ cây, gia nhập và ngày giỗ | Thứ 4 06/01 chưa gộp `RelationCommand` và tính đời | Làm đúng thứ tự FR-27, FR-28, FR-31. Nghề nghiệp, học vấn lùi sang Thứ 2 tuần 4. Người 4 làm giao diện trước bằng JSON mẫu | Người 3 |
| R-04 | Vừa | Có người đẩy thẳng lên `main` hoặc gộp PR khi chưa ai duyệt | Lịch sử `main` có commit không qua PR, hoặc PR gộp với 0 lượt duyệt | Nhóm không bật bảo vệ nhánh; Người 1 tự quản lý `main` và là người gộp PR. Có commit không qua PR thì Người 1 xem lại, cần thì hoàn tác bằng `git revert`, và nhắc người đẩy | Người 1 |
| R-05 | Vừa | Xung đột khi gộp vì nhiều người sửa cùng tệp dùng chung | PR báo xung đột ở `common/`, `api.js`, CSS chung hoặc migration | Chỉ người giữ phần dùng chung mới sửa, xem [bảng phân giữ](../../CONTRIBUTING.md#9-pull-request). PR nhỏ, gộp trong ngày, kéo `main` mỗi sáng | Người 1 |
| R-06 | Vừa | SRS thiếu hoặc mâu thuẫn, mỗi người hiểu một kiểu | `srs-issues.md` còn dòng "Chờ chốt" khi bắt đầu tuần 2 | Chốt ở buổi họp Thứ 5 24/12, ưu tiên nhóm "Cần chốt trước khi viết mã" | Người 1 |
| R-07 | Vừa | Nhóm chưa quen Git: mất mã, commit nhầm tệp | Có tệp `.env`, `target/` hoặc tệp nén trong PR; có người gửi mã qua chat | Làm thử một vòng tạo nhánh, mở PR, duyệt, gộp. Lộ khóa bí mật thì đổi khóa ngay, không chỉ xóa tệp | Người 1 |
| R-08 | Vừa | Có người ốm, bận thi hoặc nghỉ dài | 2 ngày liền không có commit mới và không báo nhóm | Giao việc đang chặn người khác cho người dùng kết quả đó; phần còn lại chuyển sang danh sách được lùi | Người 1 |
| R-09 | Đã đóng 23/12 (giảng viên xác nhận Java Spring Boot) | Giảng viên yêu cầu backend khác Java Spring Boot | Chưa có câu trả lời của giảng viên trước Thứ 2 28/12 | Hỏi lại trước khi viết mã. Sơ đồ và tài liệu gần như giữ nguyên, chỉ sơ đồ class phải vẽ lại | Người 1 |

### Kỹ thuật

| Mã | Mức | Rủi ro | Dấu hiệu | Cách xử lý | Người theo dõi |
|---|---|---|---|---|---|
| R-10 | Cao | Sai quyền: người dòng họ này xem hoặc sửa được dữ liệu dòng họ khác | API nhận `id` của dòng họ khác mà trả 200 | Mọi truy vấn lọc theo `family_id`; mỗi module có kiểm thử với `id` của dòng họ khác. Lỗi loại này sửa trước mọi việc khác | Người 1 |
| R-11 | Vừa | Docker không chạy trên máy yếu | Chủ nhật 27/12 có người chưa chạy được `docker compose up` | Chỉ chạy MySQL bằng Docker, chạy backend trực tiếp trên máy | Người 5 |
| R-12 | Vừa | Tài liệu, ERD và migration lệch nhau | Tên cột trong `V*.sql` khác `erd-full` hoặc `database-design.md` | Chỉ Người 2 sửa ERD đầy đủ. Migration đã gộp thì không sửa, viết tệp mới | Người 2 |
| R-13 | Vừa | Tham chiếu vòng giữa `family`, `branch`, `person` làm migration lỗi | Flyway dừng khi tạo khóa ngoại | Tạo bảng trước, thêm khóa ngoại sau bằng `ALTER TABLE` | Người 2 |
| R-14 | Vừa | Nhiều tab cùng làm mới token, người dùng bị đăng xuất nhầm | Mở 3 tab, để quá 15 phút thì có tab về trang đăng nhập | `auth.js` dùng Web Locks, mỗi lúc chỉ một tab gọi làm mới | Người 1 |
| R-15 | Vừa | Giới hạn đăng nhập đếm chung IP của Nginx, khóa nhầm mọi người | Người thứ hai đăng nhập đã nhận `RATE_001` | Đọc IP thật từ `X-Real-IP`, chỉ tin giá trị do Nginx gửi | Người 1 |
| R-16 | Vừa | Cây chậm hoặc rối khi dòng họ lớn | API cây trên 1 giây với 5.000 người; thẻ vợ chồng nằm xa nhau | Lấy dữ liệu bằng `WITH RECURSIVE` có giới hạn độ sâu, tải thêm theo nhánh. Gộp cặp vợ chồng thành một nút khi tính bố cục | Người 4 |
| R-17 | Vừa | Sai ngày âm, nhất là tháng nhuận và ngày 30 | Kết quả lệch với `lunar-calendar.csv` | Kiểm tra múi giờ UTC+7 trước. Sửa thuật toán, không thêm bảng ngoại lệ. Lưu UTC, chỉ đổi giờ khi hiển thị và khi tính ngày âm | Người 5 |
| R-18 | Vừa | Thông báo tức thời tới trễ hoặc làm đầy bộ nhớ | Thông báo tới theo cụm; số kết nối không giảm khi đóng tab | Tắt đệm và nén cho luồng SSE ở Nginx; gỡ kết nối trong `onCompletion`, `onTimeout`, `onError` | Người 6 |
| R-19 | Vừa | Tải tệp trễ, chặn ảnh đại diện và ảnh sự kiện | Thứ 4 30/12 chưa có `/media` | Làm `/media` trước bảng tin; Người 3 và 5 làm phần không có ảnh trước | Người 6 |
| R-20 | Vừa | PDF hỏng dấu tiếng Việt | Bản xuất thử có ô vuông thay chữ | Thứ 4 13/01 xuất thử một trang đủ dấu, nhúng phông vào mã nguồn | Người 2 |
| R-21 | Thấp | Khôi phục nhầm làm mất dữ liệu | Khôi phục xong thiếu bản ghi mới nhất | Tự tạo một bản sao lưu ngay trước khi khôi phục; chỉ thử trên máy của nhóm | Người 5 |

### Tuần cuối và bảo vệ

| Mã | Mức | Rủi ro | Dấu hiệu | Cách xử lý | Người theo dõi |
|---|---|---|---|---|---|
| R-22 | Cao | Kiểm thử chéo bị bỏ dở vì ai cũng lo sửa lỗi của mình | Tối Thứ 2 18/01 còn test case chưa có kết quả | Thứ 2 chỉ kiểm thử, Thứ 3 mới sửa, trừ lỗi Nghiêm trọng | Người 6 |
| R-23 | Vừa | Quá nhiều lỗi quyền phát hiện cuối tuần 4 | Bảng kiểm tra quyền dưới 100% vào Thứ 7 16/01 | Sửa lỗi sai quyền trước, lùi chức năng ưu tiên Thấp | Người 1 |
| R-24 | Vừa | Báo cáo gộp từ nhiều tệp bị vỡ định dạng, thiếu phần | 12:00 Thứ 6 22/01 còn người chưa gửi | Gửi trước mẫu Word có sẵn kiểu tiêu đề, mọi người viết vào mẫu | Người 1 |
| R-25 | Vừa | Ảnh trong hướng dẫn sử dụng khác giao diện thật | Giao diện còn sửa sau Thứ 4 20/01 | Chỉ chụp ảnh sau khi Người 4 xác nhận đã chốt giao diện | Người 3 |
| R-26 | Vừa | Hỏng máy, mất mạng hoặc lỗi chức năng khi demo | Không chạy được kịch bản ở buổi tổng duyệt | Có máy thứ hai cài sẵn `v1.0`, slide PDF trên USB, video dự phòng, bản sao lưu dữ liệu demo | Người 5 |

## 8. Bộ sản phẩm nộp

Danh mục này là đề xuất của nhóm. Thứ 2 18/01 Người 1 đối chiếu lại với yêu cầu nộp bài của giảng viên.

| Sản phẩm | Phụ trách | Hạn |
|---|---|---|
| Tài liệu API: `docs/openapi`, bộ Postman | Người 6 | Thứ 5 21/01 |
| Hướng dẫn cài đặt, vận hành: `README.md`, `docs/operations.md` | Người 5 | Thứ 5 21/01 |
| Tài liệu đặc tả yêu cầu, cập nhật theo `srs-issues.md` | Người 3 | Thứ 6 22/01 |
| Bộ sơ đồ | Người 4 | Thứ 6 22/01 |
| Thiết kế cơ sở dữ liệu và migration | Người 2 | Thứ 6 22/01 |
| Test Plan, Test Report | Người 6 | Thứ 7 23/01 |
| Mã nguồn (tag `v1.0`), báo cáo tổng kết | Người 1 | Chủ nhật 24/01 |
| Hướng dẫn sử dụng | Người 3 | Chủ nhật 24/01 |
| Slide | Người 4 | Chủ nhật 24/01 |
| Video demo | Người 5 | Chủ nhật 24/01 |
| Bảng phân công, biên bản họp | Người 2 | Chủ nhật 24/01 |

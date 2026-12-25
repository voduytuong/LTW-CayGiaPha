# Tổng hợp wireframe

Đủ 35 màn hình ở SRS Bảng 4.5, thêm bản điện thoại của cây gia phả, trang chủ khi đã đăng nhập và khung chung. Mỗi hình có tệp nguồn `.drawio` cùng tên trong [wireframes](wireframes). Bản đồ các trang: [sitemap](sitemap.png). Màu, cỡ chữ, khoảng cách: [design-tokens.md](design-tokens.md).

Wireframe chỉ vẽ đen trắng; màu áp dụng ở tuần 2 bằng CSS.

## Khung chung

| Trang | Tệp HTML | Phụ trách | Hình |
|---|---|---|---|
| Khung trong dòng họ, máy tính | Dùng cho mọi trang trong dòng họ | Khôi | [layout.png](wireframes/layout.png) |
| Khung trong dòng họ, điện thoại | Dùng cho mọi trang trong dòng họ | Khôi | [layout-mobile.png](wireframes/layout-mobile.png) |

## Công khai

| Trang | Tệp HTML | Phụ trách | Hình |
|---|---|---|---|
| Trang chủ cho khách | `index.html` | Khôi | [index.png](wireframes/index.png) |
| Trang chủ khi đã đăng nhập | `index.html` | Khôi | [index-member.png](wireframes/index-member.png) |
| Đăng nhập | `login.html` | Duy Tường | [login.png](wireframes/login.png) |
| Đăng ký | `register.html` | Duy Tường | [register.png](wireframes/register.png) |
| Đặt lại mật khẩu | `reset-password.html` | Duy Tường | [reset-password.png](wireframes/reset-password.png) |
| Điều khoản sử dụng | `terms.html` | Khôi | [terms.png](wireframes/terms.png) |
| Chính sách bảo mật | `privacy.html` | Khôi | [privacy.png](wireframes/privacy.png) |
| Trang lỗi 403 | `403.html` | Khôi | [403.png](wireframes/403.png) |
| Trang lỗi 404 | `404.html` | Khôi | [404.png](wireframes/404.png) |
| Trang lỗi 500 | `500.html` | Khôi | [500.png](wireframes/500.png) |

## Cá nhân

| Trang | Tệp HTML | Phụ trách | Hình |
|---|---|---|---|
| Bảng điều khiển | `dashboard.html` | Thùy Dương | [dashboard.png](wireframes/dashboard.png) |
| Hồ sơ cá nhân | `profile.html` | Duy Tường | [profile.png](wireframes/profile.png) |
| Thông báo | `notifications.html` | Thái Sơn | [notifications.png](wireframes/notifications.png) |
| Bắt đầu, gia nhập dòng họ | `join-family.html` | Quân | [join-family.png](wireframes/join-family.png) |
| Đang chờ duyệt | `pending.html` | Quân | [pending.png](wireframes/pending.png) |

## Gia phả

| Trang | Tệp HTML | Phụ trách | Hình |
|---|---|---|---|
| Cây gia phả, máy tính | `tree.html` | Khôi | [tree.png](wireframes/tree.png) |
| Cây gia phả, điện thoại | `tree.html` | Khôi | [tree-mobile.png](wireframes/tree-mobile.png) |
| Hồ sơ thành viên | `person.html` | Minh Hiếu | [person.png](wireframes/person.png) |
| Danh sách thành viên | `persons.html` | Minh Hiếu | [persons.png](wireframes/persons.png) |
| Tra cứu xưng hô | `relationship.html` | Khôi | [relationship.png](wireframes/relationship.png) |
| Danh bạ | `directory.html` | Minh Hiếu | [directory.png](wireframes/directory.png) |

## Cộng đồng, di sản, sự kiện

| Trang | Tệp HTML | Phụ trách | Hình |
|---|---|---|---|
| Bảng tin | `feed.html` | Thái Sơn | [feed.png](wireframes/feed.png) |
| Thông báo dòng họ | `announcements.html` | Thái Sơn | [announcements.png](wireframes/announcements.png) |
| Di sản | `heritage.html` | Minh Hiếu | [heritage.png](wireframes/heritage.png) |
| Danh sách sự kiện | `events.html` | Thùy Dương | [events.png](wireframes/events.png) |
| Chi tiết sự kiện | `event.html` | Thùy Dương | [event.png](wireframes/event.png) |
| Lịch âm dương, lịch giỗ | `calendar.html` | Thùy Dương | [calendar.png](wireframes/calendar.png) |

## Quản lý dòng họ

| Trang | Tệp HTML | Phụ trách | Hình |
|---|---|---|---|
| Thông tin dòng họ và chi họ | `family.html` | Quân | [family.png](wireframes/family.png) |
| Duyệt gia nhập | `join-requests.html` | Quân | [join-requests.png](wireframes/join-requests.png) |
| Vai trò, trưởng chi | `family-roles.html` | Quân | [family-roles.png](wireframes/family-roles.png) |
| Báo cáo vi phạm | `reports.html` | Thái Sơn | [reports.png](wireframes/reports.png) |
| Thống kê và báo cáo | `statistics.html` | Quân | [statistics.png](wireframes/statistics.png) |

## Quản trị hệ thống

| Trang | Tệp HTML | Phụ trách | Hình |
|---|---|---|---|
| Người dùng | `admin/users.html` | Duy Tường | [admin-users.png](wireframes/admin-users.png) |
| Kiểm duyệt | `admin/moderation.html` | Thái Sơn | [admin-moderation.png](wireframes/admin-moderation.png) |
| Nhật ký kiểm toán | `admin/audit-logs.html` | Duy Tường | [admin-audit-logs.png](wireframes/admin-audit-logs.png) |
| Sao lưu, khôi phục | `admin/backups.html` | Thùy Dương | [admin-backups.png](wireframes/admin-backups.png) |
| Cấu hình | `admin/configs.html` | Duy Tường | [admin-configs.png](wireframes/admin-configs.png) |

## Quy ước chung khi vẽ và làm giao diện

- Trang trong dòng họ dùng khung [layout](wireframes/layout.png): thanh trên, thanh bên 11 mục đúng thứ tự ở SRS Bảng 4.2, breadcrumb, tiêu đề trang, nút chính ở góc phải tiêu đề.
- Trang công khai dùng thanh trên có Đăng nhập, Đăng ký và chân trang như [index](wireframes/index.png), không có thanh bên.
- Trang quản trị dùng cùng khung, thanh bên đổi thành 5 mục quản trị.
- Nút chính nền đậm, chữ là động từ cụ thể. Trong hộp thoại, nút hủy ở bên trái, nút chính ở bên phải.
- Lỗi nhập liệu hiện ngay dưới ô. Kết quả thao tác hiện bằng toast ở góc dưới bên phải.
- Điện thoại theo [layout-mobile](wireframes/layout-mobile.png): một cột, nút ba gạch, thanh đáy 5 mục, nút cao từ 44 px, hộp thoại trượt từ dưới lên.

## Kết quả rà soát (25/12/2026)

| Nhóm trang | Nhận xét |
|---|---|
| Duy Tường: login, register, reset-password, profile, admin-users, admin-configs, admin-audit-logs | Đủ nội dung, có bản điện thoại và trạng thái lỗi. Khi viết HTML, đổi tên logo và menu theo khung chung. |
| Quân: family, join-requests, family-roles, statistics, join-family, pending | Đúng khung chung. |
| Minh Hiếu: person, persons, directory, heritage | Đúng khung chung. |
| Khôi: tree, tree-mobile, relationship, index, index-member, terms, privacy, 403, 404, 500 | Đúng khung chung. |
| Thùy Dương: dashboard, events, event, calendar, admin-backups | Đủ khối nội dung nhưng vẽ trước khi có khung chung: thanh trên, thanh bên còn để trống. Khi viết HTML, đặt nội dung vào khung layout. |
| Thái Sơn: feed, announcements, notifications, reports, admin-moderation | Đúng khung chung. |

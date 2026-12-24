# Thiết kế cơ sở dữ liệu – Website Cây Gia Phả Tương Tác

- Phiên bản: 0.1 – bản thiết kế tài liệu theo SRS chương 7 và ERD các module hiện có.
- Hệ quản trị: MySQL 8.0.16 trở lên; khóa định danh UUID lưu `CHAR(36)`; thời gian lưu UTC.
- Quy ước: tên bảng/cột `snake_case`; xóa mềm bằng `deleted_at`; các bảng nghiệp vụ (trừ `audit_log`) dùng `created_at`, `updated_at`, `created_by`, `updated_by`, `deleted_at` theo SRS.
- Phạm vi: 28 bảng. ERD tổng thể nằm tại `docs/diagrams/erd/erd-full.drawio`.

## 1. Phân nhóm 28 bảng

| Phân hệ | Bảng |
|---|---|
| Auth / quản trị (7) | `users`, `role`, `user_role`, `refresh_token`, `password_reset_code`, `audit_log`, `system_config` |
| Dòng họ / thành viên (7) | `family`, `branch`, `member_verification`, `person`, `parent_child`, `marriage`, `death_report` |
| Sự kiện (2) | `event`, `event_participant` |
| Cộng đồng (7) | `post`, `comment`, `reaction`, `media`, `announcement`, `notification`, `content_report` |
| Di sản / danh bạ (5) | `heritage_document`, `family_story`, `outstanding_member`, `profession_profile`, `education_profile` |
| **Tổng** | **28** |

## 2. Quy tắc thiết kế chung

1. UUID `CHAR(36)` là PK cho các bảng nghiệp vụ.
2. FK vật lý chỉ dùng trong ranh giới module; quan hệ chéo module là tham chiếu logic và phải kiểm tra ở tầng Service theo SRS mục 7.2, 7.4.
3. Xóa mềm không dùng `ON DELETE CASCADE`; FK vật lý dùng `ON DELETE RESTRICT`.
4. Tất cả query dữ liệu theo tenant phải lọc `family_id` ở module sở hữu. Với `parent_child` và `marriage`, xác định dòng họ qua hai bản ghi `person` liên quan (SRS-24).
5. Tạo bảng trước, bổ sung FK vòng sau bằng `ALTER TABLE`, đặc biệt `branch.origin_person_id`, `branch.head_person_id` và `person.branch_id`.
6. Cột sinh dùng để bảo đảm duy nhất khi bản ghi còn hiệu lực; khi xóa mềm, biểu thức trả `NULL` để cho phép tạo lại.

## 3. Từ điển dữ liệu

> Bảng 7.2–7.9 của SRS mô tả chi tiết các bảng chính. Các trường ở module khác được tổng hợp từ ERD module tương ứng. Những thuộc tính không được SRS hoặc ERD nguồn mô tả đầy đủ được đánh dấu **cần nhóm xác nhận** trước khi viết migration thực thi.

### 3.1. Auth và quản trị

| Bảng | Cột và kiểu chính | Khóa / chỉ mục / ràng buộc |
|---|---|---|
| `users` | `id CHAR(36)`, `email VARCHAR(255)`, `password_hash VARCHAR(100)`, `full_name VARCHAR(150)`, `search_name VARCHAR(150)`, `phone VARCHAR(20) NULL`, `date_of_birth DATE`, `status VARCHAR(20)`, `lock_reason VARCHAR(255) NULL`, `last_login_at DATETIME NULL`, audit fields | PK `id`; UNIQUE `email_active` (generated: email khi chưa xóa, ngược lại NULL); INDEX `search_name`; CHECK `status` = ACTIVE/LOCKED; LOCKED yêu cầu `lock_reason` |
| `role` | `id CHAR(36)`, `code VARCHAR(30)`, `name VARCHAR(100)`, `description VARCHAR(255) NULL`, audit fields | PK `id`; UNIQUE `code` |
| `user_role` | `id CHAR(36)`, `user_id CHAR(36)`, `role_id CHAR(36)`, audit fields | PK; FK `user_id` → users; FK `role_id` → role; UNIQUE cặp user/role còn hiệu lực cần áp dụng |
| `refresh_token` | `id CHAR(36)`, `user_id CHAR(36)`, `token_hash CHAR(64)`, `expires_at DATETIME`, `revoked_at DATETIME NULL`, audit fields | PK; FK user; INDEX user/expiry; chỉ lưu SHA-256 hash, không lưu token thô |
| `password_reset_code` | `id CHAR(36)`, `user_id CHAR(36)`, `code_hash VARCHAR(100)`, `expires_at DATETIME`, `used_at DATETIME NULL`, audit fields | PK; FK user; code dùng một lần, lưu hash BCrypt; INDEX user/expiry |
| `audit_log` | `id CHAR(36)`, `actor_user_id CHAR(36)`, `action`, `entity_type`, `entity_id`, `detail`, `ip_address`, `created_at DATETIME` | PK; `actor_user_id` tham chiếu logic; append-only, không có updated/deleted fields (SRS-11) |
| `system_config` | `id CHAR(36)`, `config_key`, `config_value`, `description`, audit fields | PK; UNIQUE `config_key`; chế độ duyệt gia nhập có `MANUAL` (mặc định) hoặc `FAMILY_HEAD_ONLY` (SRS-09) |

### 3.2. Dòng họ, gia nhập, thành viên và quan hệ

| Bảng | Cột và kiểu chính | Khóa / chỉ mục / ràng buộc |
|---|---|---|
| `family` | `id CHAR(36)`, `name VARCHAR(150)`, `description TEXT NULL`, audit fields | PK `id`; `id` đồng thời là mã xin gia nhập dòng họ |
| `branch` | `id CHAR(36)`, `family_id CHAR(36)`, `name VARCHAR(150)`, `parent_branch_id CHAR(36) NULL`, `origin_person_id CHAR(36) NULL`, `head_person_id CHAR(36) NULL`, `description TEXT NULL`, audit fields | PK; FK `family_id`; self-FK `parent_branch_id`; FK origin/head tới person; FK vòng thêm sau khi tạo bảng |
| `member_verification` | `id CHAR(36)`, `user_id CHAR(36)`, `family_id CHAR(36)`, `branch_id CHAR(36) NULL`, `role VARCHAR(20)`, `status VARCHAR(20)`, `message VARCHAR(255) NULL`, `reject_reason VARCHAR(255) NULL`, `reviewed_by CHAR(36) NULL`, `reviewed_at DATETIME NULL`, audit fields | PK; FK user; family/branch là tham chiếu logic theo SRS; CHECK role MEMBER/BRANCH_ADMIN; CHECK status PENDING/APPROVED/REJECTED/CANCELLED/REMOVED; UNIQUE generated `active_user_id` cho PENDING/APPROVED chưa xóa |
| `person` | `id CHAR(36)`, `family_id CHAR(36)`, `branch_id CHAR(36) NULL`, `full_name VARCHAR(150)`, `search_name VARCHAR(150)`, `gender VARCHAR(10)`, `birth_date DATE NULL`, `birth_year SMALLINT NULL`, `birthplace VARCHAR(255) NULL`, `current_province VARCHAR(100) NULL`, `current_address VARCHAR(255) NULL`, `is_deceased BOOLEAN`, `death_date DATE NULL`, `death_time TIME NULL`, `burial_place VARCHAR(255) NULL`, `death_lunar_day TINYINT NULL`, `death_lunar_month TINYINT NULL`, `death_lunar_leap BOOLEAN`, `hold_anniversary BOOLEAN`, `avatar_media_id CHAR(36) NULL`, `user_id CHAR(36) NULL`, `note TEXT NULL`, audit fields | PK; `family_id` và `branch_id` xác định theo module; CHECK gender MALE/FEMALE/OTHER; CHECK ngày âm 1–30, tháng 1–12; CHECK death_date ≥ birth_date; user/person association unique khi còn hiệu lực; search_name INDEX |
| `parent_child` | `id CHAR(36)`, `parent_id CHAR(36)`, `child_id CHAR(36)`, `parent_role VARCHAR(10)`, `kind VARCHAR(12)`, audit fields | PK; FK hai đầu tới person; CHECK parent_id ≠ child_id; CHECK role FATHER/MOTHER; CHECK kind BIOLOGICAL/ADOPTED/STEP; generated UNIQUE `pair_key`; generated UNIQUE `bio_role_key` cho mỗi cha/mẹ ruột theo vai trò |
| `marriage` | `id CHAR(36)`, `person1_id CHAR(36)`, `person2_id CHAR(36)`, `status VARCHAR(10)`, `start_date DATE NULL`, `end_date DATE NULL`, audit fields | PK; FK hai đầu tới person; CHECK hai người khác nhau; CHECK status MARRIED/DIVORCED/WIDOWED; một hôn nhân MARRIED tại một thời điểm được kiểm tra trong Service |
| `death_report` | `id CHAR(36)`, `person_id CHAR(36)`, `reporter_user_id CHAR(36)`, `status`, `confirmed_by CHAR(36) NULL`, `confirmed_at DATETIME NULL`, `reason TEXT`, audit fields | PK; person FK trong module; reporter/reviewer tham chiếu user theo boundary; mỗi person tối đa một báo mất PENDING; chi tiết enum cần đối chiếu ERD/state của Người 3 trước migration |

### 3.3. Sự kiện

| Bảng | Cột và kiểu chính | Khóa / chỉ mục / ràng buộc |
|---|---|---|
| `event` | `id CHAR(36)`, `family_id CHAR(36)`, `branch_id CHAR(36) NULL`, `event_type VARCHAR(20)`, `memorial_person_id CHAR(36) NULL`, `anniversary_year SMALLINT NULL`, `title VARCHAR(255)`, `description TEXT NULL`, `start_at DATETIME`, `end_at DATETIME NULL`, `location VARCHAR(255) NULL`, `hidden_at DATETIME NULL`, `anniversary_key VARCHAR(41)`, audit fields | PK; family/person là tham chiếu logic; CHECK type ANNIVERSARY/MEETING/WEDDING/OTHER; CHECK end_at > start_at; ANNIVERSARY bắt buộc memorial_person_id; generated UNIQUE anniversary_key mỗi người mỗi năm âm lịch |
| `event_participant` | `id CHAR(36)`, `family_id CHAR(36)`, `event_id CHAR(36)`, `user_id CHAR(36)`, `rsvp_status VARCHAR(20)`, `checked_in_at DATETIME NULL`, `reminded_24h_at DATETIME NULL`, `reminded_1h_at DATETIME NULL`, `active_key VARCHAR(73)`, audit fields | PK; FK event; user/family tham chiếu logic; generated UNIQUE active_key để mỗi user có một đăng ký còn hiệu lực cho một sự kiện; enum RSVP cần xác nhận với state diagram Người 5 |

### 3.4. Cộng đồng, thông báo và kiểm duyệt

| Bảng | Cột và kiểu chính | Khóa / chỉ mục / ràng buộc |
|---|---|---|
| `post` | `id CHAR(36)`, `family_id CHAR(36)`, `branch_id CHAR(36) NULL`, `author_id CHAR(36)`, `post_type VARCHAR(20)`, `audience VARCHAR(20)`, `content TEXT`, `hidden_at DATETIME NULL`, audit fields | PK; family/branch/author là tham chiếu logic; CHECK type NORMAL/NEWS; CHECK audience FAMILY/BRANCH/DESCENDANTS |
| `comment` | `id CHAR(36)`, `family_id CHAR(36)`, `post_id CHAR(36)`, `author_id CHAR(36)`, `parent_comment_id CHAR(36) NULL`, `content TEXT`, `hidden_at DATETIME NULL`, audit fields | PK; FK post; self-reference parent_comment_id; một cấp trả lời theo SRS-30; tác giả tham chiếu logic |
| `reaction` | `id CHAR(36)`, `family_id CHAR(36)`, `post_id CHAR(36)`, `user_id CHAR(36)`, `reaction_type VARCHAR(20)`, audit fields | PK; FK post; CHECK LIKE/LOVE/HAHA/SAD; UNIQUE `(post_id,user_id)` khi chưa xóa (nên dùng generated active key để hỗ trợ thả lại sau xóa mềm) |
| `media` | `id CHAR(36)`, `family_id CHAR(36)`, `owner_type VARCHAR(30)`, `owner_id CHAR(36) NULL`, `storage_key VARCHAR(255)`, `original_name VARCHAR(255) NULL`, `mime_type VARCHAR(100)`, `file_size BIGINT`, audit fields | PK; UNIQUE storage_key; CHECK file_size > 0; owner là tham chiếu đa hình logic |
| `announcement` | `id CHAR(36)`, `family_id CHAR(36)`, `branch_id CHAR(36) NULL`, `title VARCHAR(255)`, `content TEXT`, `is_pinned BOOLEAN`, `pinned_at DATETIME NULL`, audit fields | PK; family/branch tham chiếu logic |
| `notification` | `id CHAR(36)`, `family_id CHAR(36)`, `recipient_user_id CHAR(36)`, `notification_type VARCHAR(40)`, `title VARCHAR(255)`, `body TEXT NULL`, `payload JSON NULL`, `is_read BOOLEAN`, `read_at DATETIME NULL`, `created_at`, `updated_at`, `deleted_at` | PK; recipient tham chiếu logic; INDEX `(recipient_user_id, created_at)` theo SRS-31; không dùng UUID id để phân trang thời gian |
| `content_report` | `id CHAR(36)`, `family_id CHAR(36)`, `target_type VARCHAR(20)`, `target_id CHAR(36)`, `reporter_id CHAR(36)`, `reason TEXT`, `status VARCHAR(20)`, `resolved_by CHAR(36) NULL`, `resolved_at DATETIME NULL`, `resolution_note TEXT NULL`, timestamps | PK; CHECK target POST/COMMENT/EVENT/ANNOUNCEMENT; target/reporter/resolver tham chiếu logic; status PENDING/HIDDEN/DISMISSED theo luồng xử lý |

### 3.5. Di sản và danh bạ

| Bảng | Cột và kiểu chính | Khóa / chỉ mục / ràng buộc |
|---|---|---|
| `heritage_document` | `id CHAR(36)`, `family_id CHAR(36)`, `media_id CHAR(36)`, `title`, `description`, document metadata, audit fields | PK; family/media tham chiếu logic; chi tiết metadata cần xác nhận với module Heritage trước migration |
| `family_story` | `id CHAR(36)`, `family_id CHAR(36)`, `media_id CHAR(36) NULL`, `author_id CHAR(36)`, `title`, `content`, audit fields | PK; family/media/author tham chiếu logic; độ dài/NULL cần xác nhận theo ERD nguồn |
| `outstanding_member` | `id CHAR(36)`, `family_id CHAR(36)`, `person_id CHAR(36)`, danh hiệu/mô tả, audit fields | PK; FK person theo ERD module; family tham chiếu logic |
| `profession_profile` | `id CHAR(36)`, `family_id CHAR(36)`, `person_id CHAR(36)`, `profession`, `position`, `workplace`, `field`, audit fields | PK; FK person; family tham chiếu logic; index person_id |
| `education_profile` | `id CHAR(36)`, `family_id CHAR(36)`, `person_id CHAR(36)`, `school`, `major`, `degree`, audit fields | PK; FK person; family tham chiếu logic; index person_id |

## 4. Quan hệ và ranh giới module

- Auth vật lý: `users`–`user_role`–`role`; `users`–`refresh_token`; `users`–`password_reset_code`.
- Membership: `member_verification.user_id` FK đến `users`; `family_id`/`branch_id` tham chiếu logic theo SRS và thiết kế module.
- Family / genealogy: `family`–`branch`; `branch.parent_branch_id` tự tham chiếu; `person` gắn với family/branch; `parent_child` và `marriage` nối các `person`.
- `parent_child` và `marriage` không có `family_id`; lọc tenant bằng join tới `person` cả hai đầu (SRS-24).
- Events: `event`–`event_participant` là quan hệ 1:N; liên kết tới family/person/user khác module được kiểm tra ở Service.
- Community: `post`–`comment`, `post`–`reaction`; các liên kết owner/content đa hình (media, content_report) là tham chiếu logic.
- Heritage/Directory: các hồ sơ nghề nghiệp/học vấn/người tiêu biểu FK tới `person`; media dùng tham chiếu logic.

## 5. Chỉ mục, UNIQUE và CHECK bắt buộc

| Bảng | Ràng buộc / chỉ mục |
|---|---|
| users | UNIQUE `email_active`; INDEX `search_name`; CHECK trạng thái và lock_reason |
| role | UNIQUE `code` |
| user_role | UNIQUE `(user_id, role_id)` cho bản ghi còn hiệu lực |
| member_verification | UNIQUE generated `active_user_id`; CHECK role/status |
| person | INDEX `search_name`; CHECK gender, death_date, ngày/tháng âm lịch |
| parent_child | CHECK parent ≠ child; UNIQUE generated `pair_key`; UNIQUE generated `bio_role_key` |
| marriage | CHECK person1 ≠ person2; CHECK status; Service đảm bảo một MARRIED active tại một thời điểm |
| death_report | UNIQUE có điều kiện cho một report PENDING/person (generated active key) |
| event | CHECK event_type; CHECK end_at > start_at; ANNIVERSARY phải có memorial_person_id; UNIQUE generated anniversary_key |
| event_participant | UNIQUE generated active_key; CHECK rsvp_status theo state diagram |
| reaction | UNIQUE active `(post_id,user_id)`; CHECK reaction_type |
| media | UNIQUE storage_key; CHECK file_size > 0; validate MIME thực ở Service |
| notification | INDEX `(recipient_user_id, created_at)` |
| content_report | CHECK target_type và status |
| profession_profile, education_profile, outstanding_member | INDEX `person_id`; UNIQUE nếu nghiệp vụ chỉ cho một profile/person cần xác nhận |

## 6. Ghi chú triển khai MySQL

- MySQL chỉ thực thi CHECK đáng tin cậy từ 8.0.16 trở lên.
- Generated columns dùng `CASE WHEN deleted_at IS NULL THEN ... ELSE NULL END` để hỗ trợ unique khi chưa xóa.
- Với khóa sinh ghép, phải chốt độ dài/cách ghép và collation trước migration; tránh vượt kích thước VARCHAR.
- Quan hệ nhiều vai trò đến cùng bảng (ví dụ marriage.person1_id/person2_id) cần hai FK riêng.
- `audit_log` là append-only theo SRS-11.
- Không tạo FK chéo module chỉ để vẽ đường liền trong ERD; dùng nét đứt/chú giải `logical`.

## 7. Các điểm cần xác nhận trước khi viết SQL migration

1. ERD nguồn community đánh dấu một số enum có dấu `*` là đề xuất; chốt `post_type`, `audience`, `reaction_type`, `content_report.target_type` cùng Người 6.
2. Chi tiết cột bổ sung/enum của `death_report` cần đối chiếu sơ đồ trạng thái và ERD Người 3.
3. Metadata đầy đủ của `heritage_document`, `family_story`, `outstanding_member`, `profession_profile`, `education_profile` cần đối chiếu ERD Người 3 và SRS bản cuối.
4. `event_participant.rsvp_status`, các trường nhắc lịch và unique `active_key` cần chốt cùng Người 5.
5. Chốt kiểu / cột timestamp audit trên toàn bộ bảng để migration thống nhất.

## 8. Tài liệu tham chiếu

- SRS Website Cây Gia Phả Tương Tác, chương 5.5 và chương 7 (mục 7.1–7.4), cùng `docs/requirements/srs-issues.md`.
- ERD module: `erd-account.drawio`, `erd-family.drawio`, `erd-person.drawio`, `erd-heritage.drawio`, `erd-event.drawio`, `erd-community.drawio`.

# Thiết kế cơ sở dữ liệu – Website Cây Gia Phả Tương Tác

- Phiên bản: 0.3, theo SRS chương 7, ERD các module và business-rules.md.
- MySQL 8.4; UUID lưu `CHAR(36)`; thời gian lưu UTC.
- Tên bảng, cột `snake_case`; xóa mềm bằng `deleted_at`.
- 28 bảng. ERD tổng thể: `docs/diagrams/erd/erd-full.drawio`.

## 1. Phân nhóm

| Phân hệ | Bảng |
|---|---|
| Auth / quản trị (8) | `users`, `role`, `user_role`, `refresh_token`, `password_reset_code`, `member_verification`, `audit_log`, `system_config` |
| Dòng họ / thành viên (6) | `family`, `branch`, `person`, `parent_child`, `marriage`, `death_report` |
| Sự kiện (2) | `event`, `event_participant` |
| Cộng đồng (7) | `media`, `post`, `comment`, `reaction`, `announcement`, `notification`, `content_report` |
| Di sản / danh bạ (5) | `heritage_document`, `family_story`, `outstanding_member`, `profession_profile`, `education_profile` |

## 2. Quy tắc chung

1. Khóa ngoại vật lý chỉ dùng trong ranh giới module, `ON DELETE RESTRICT`. `member_verification` thuộc module Auth (SRS Bảng 5.3), nên `user_id` là khóa ngoại tới `users`, còn `family_id`, `branch_id` là tham chiếu logic sang module Genealogy.
2. Quan hệ chéo module là tham chiếu logic (L), kiểm tra ở tầng Service (SRS 7.2).
3. Cột sinh trả `NULL` khi bản ghi đã xóa mềm để UNIQUE chỉ áp dụng cho bản ghi còn hiệu lực.
4. Mọi truy vấn lọc theo `family_id`; `parent_child`, `marriage` lọc bằng cách nối sang `person` ở cả hai đầu (SRS-24).
5. ERD di sản, danh bạ ghi `VARCHAR` không kèm độ dài; độ dài trong tệp này là giá trị dùng để viết migration.
6. Cột `Mặc định` để trống nghĩa là không có giá trị mặc định ở cơ sở dữ liệu. `id`, `created_at`, `updated_at`, `created_by`, `updated_by` do ứng dụng ghi (`BaseEntity`).

## 3. Từ điển dữ liệu

Khóa: PK khóa chính, FK khóa ngoại, L tham chiếu logic, UQ duy nhất, IX chỉ mục, CK ràng buộc CHECK.

### Auth / quản trị

#### `users`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `email` | VARCHAR(255) | Không |  |  |  |
| `email_active` | VARCHAR(255) (cột sinh) | Có |  | UQ |  |
| `password_hash` | VARCHAR(100) | Không |  |  |  |
| `full_name` | VARCHAR(150) | Không |  |  |  |
| `search_name` | VARCHAR(150) | Không |  | IX |  |
| `phone` | VARCHAR(20) | Có |  |  |  |
| `date_of_birth` | DATE | Không |  |  |  |
| `status` | VARCHAR(20) | Không | 'ACTIVE' | CK |  |
| `lock_reason` | VARCHAR(255) | Có |  |  |  |
| `last_login_at` | DATETIME | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

status: ACTIVE, LOCKED. LOCKED bắt buộc có lock_reason (CHECK). email_active = email khi chưa xóa mềm, ngược lại NULL.

#### `role`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `code` | VARCHAR(30) | Không |  | UQ |  |
| `name` | VARCHAR(100) | Không |  |  |  |
| `description` | VARCHAR(255) | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

code: MEMBER, SYSTEM_ADMIN.

#### `user_role`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `user_id` | CHAR(36) | Không |  | FK, UQ | users.id |
| `role_id` | CHAR(36) | Không |  | FK | role.id |
| `role_id_active` | CHAR(36) (cột sinh) | Có |  | UQ |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

UNIQUE (user_id, role_id_active); role_id_active = role_id khi chưa xóa mềm.

#### `refresh_token`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `user_id` | CHAR(36) | Không |  | FK, IX | users.id |
| `token_hash` | CHAR(64) | Không |  | UQ |  |
| `expires_at` | DATETIME | Không |  | IX |  |
| `revoked_at` | DATETIME | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

Chỉ lưu SHA-256 của token.

#### `password_reset_code`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `user_id` | CHAR(36) | Không |  | FK, IX | users.id |
| `code_hash` | VARCHAR(100) | Không |  |  |  |
| `expires_at` | DATETIME | Không |  |  |  |
| `failed_attempts` | TINYINT | Không | 0 |  |  |
| `used_at` | DATETIME | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

Mã dùng một lần, lưu BCrypt. Nhập sai 5 lần thì mã bị hủy.

#### `member_verification`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `user_id` | CHAR(36) | Không |  | FK, IX | users.id |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `branch_id` | CHAR(36) | Có |  | L | branch.id |
| `role` | VARCHAR(20) | Không | 'MEMBER' | CK |  |
| `status` | VARCHAR(20) | Không | 'PENDING' | CK |  |
| `message` | VARCHAR(255) | Có |  |  |  |
| `reject_reason` | VARCHAR(255) | Có |  |  |  |
| `reviewed_by` | CHAR(36) | Có |  | L | users.id |
| `reviewed_at` | DATETIME | Có |  |  |  |
| `active_user_id` | CHAR(36) (cột sinh) | Có |  | UQ |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

role: MEMBER, BRANCH_ADMIN. status: PENDING, APPROVED, REJECTED, CANCELLED, REMOVED. active_user_id = user_id khi PENDING hoặc APPROVED và chưa xóa.

#### `audit_log`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `actor_user_id` | CHAR(36) | Có |  | L, IX | users.id |
| `actor_role` | VARCHAR(20) | Có |  |  |  |
| `action` | VARCHAR(60) | Không |  | IX |  |
| `target_type` | VARCHAR(40) | Có |  |  |  |
| `target_id` | CHAR(36) | Có |  |  |  |
| `family_id` | CHAR(36) | Có |  | L | family.id |
| `ip_address` | VARCHAR(45) | Có |  |  |  |
| `detail` | JSON | Có |  |  |  |
| `created_at` | DATETIME | Không |  | IX |  |

Chỉ thêm, không sửa, không xóa (SRS-11).

#### `system_config`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `config_key` | VARCHAR(100) | Không |  | UQ |  |
| `config_value` | VARCHAR(500) | Không |  |  |  |
| `value_type` | VARCHAR(20) | Không |  |  |  |
| `description` | VARCHAR(255) | Không |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

membership.approval_mode: MANUAL (mặc định) hoặc FAMILY_HEAD_ONLY, áp dụng chung toàn hệ thống (FR-87, SRS-09).

### Dòng họ / thành viên

#### `family`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `name` | VARCHAR(150) | Không |  |  |  |
| `description` | TEXT | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

id đồng thời là mã xin gia nhập dòng họ.

#### `branch`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | FK, IX | family.id |
| `name` | VARCHAR(150) | Không |  |  |  |
| `parent_branch_id` | CHAR(36) | Có |  | FK, IX | branch.id |
| `origin_person_id` | CHAR(36) | Có |  | FK | person.id |
| `head_person_id` | CHAR(36) | Có |  | FK | person.id |
| `description` | TEXT | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

FK tới person thêm bằng ALTER TABLE sau khi tạo person.

#### `person`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | FK, IX | family.id |
| `branch_id` | CHAR(36) | Có |  | FK, IX | branch.id |
| `full_name` | VARCHAR(150) | Không |  |  |  |
| `search_name` | VARCHAR(150) | Không |  | IX |  |
| `gender` | VARCHAR(10) | Không |  | CK |  |
| `birth_date` | DATE | Có |  |  |  |
| `birth_year` | SMALLINT | Có |  |  |  |
| `birthplace` | VARCHAR(255) | Có |  |  |  |
| `current_province` | VARCHAR(100) | Có |  |  |  |
| `current_address` | VARCHAR(255) | Có |  |  |  |
| `is_deceased` | BOOLEAN | Không | FALSE |  |  |
| `death_date` | DATE | Có |  | CK |  |
| `death_time` | TIME | Có |  |  |  |
| `burial_place` | VARCHAR(255) | Có |  |  |  |
| `death_lunar_day` | TINYINT | Có |  | CK |  |
| `death_lunar_month` | TINYINT | Có |  | CK |  |
| `death_lunar_leap` | BOOLEAN | Không | FALSE |  |  |
| `hold_anniversary` | BOOLEAN | Không | FALSE |  |  |
| `avatar_media_id` | CHAR(36) | Có |  | L | media.id |
| `user_id` | CHAR(36) | Có |  | L | users.id |
| `active_user_id` | CHAR(36) (cột sinh) | Có |  | UQ |  |
| `note` | TEXT | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

gender: MALE, FEMALE, OTHER. Còn sống phải có birth_date. death_date không trước birth_date. Ngày âm 1–30, tháng 1–12. active_user_id = user_id khi chưa xóa.

#### `parent_child`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `parent_id` | CHAR(36) | Không |  | FK, IX | person.id |
| `child_id` | CHAR(36) | Không |  | FK, IX | person.id |
| `parent_role` | VARCHAR(10) | Không |  | CK |  |
| `kind` | VARCHAR(12) | Không | 'BIOLOGICAL' | CK |  |
| `pair_key` | VARCHAR(73) (cột sinh) | Có |  | UQ |  |
| `bio_role_key` | VARCHAR(47) (cột sinh) | Có |  | UQ |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

parent_role: FATHER, MOTHER. kind: BIOLOGICAL, ADOPTED, STEP. parent_id khác child_id. Lọc family_id qua person (SRS-24).

#### `marriage`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `person1_id` | CHAR(36) | Không |  | FK, IX | person.id |
| `person2_id` | CHAR(36) | Không |  | FK, IX | person.id |
| `status` | VARCHAR(10) | Không | 'MARRIED' | CK |  |
| `start_date` | DATE | Có |  |  |  |
| `end_date` | DATE | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

status: MARRIED, DIVORCED, WIDOWED. Hai người khác nhau. Service bảo đảm mỗi người chỉ một MARRIED.

#### `death_report`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | FK, IX | family.id |
| `person_id` | CHAR(36) | Không |  | FK, IX | person.id |
| `reporter_id` | CHAR(36) | Không |  | L | users.id |
| `confirmer_id` | CHAR(36) | Có |  | L | users.id |
| `death_date` | DATE | Không |  |  |  |
| `status` | VARCHAR(20) | Không | 'PENDING' | CK |  |
| `pending_key` | CHAR(36) (cột sinh) | Có |  | UQ |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

status: PENDING, CONFIRMED, EXPIRED (hết hạn sau 7 ngày). pending_key = person_id khi PENDING và chưa xóa (QT-30 đến QT-33).

### Sự kiện

#### `event`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `branch_id` | CHAR(36) | Có |  | L | branch.id |
| `event_type` | VARCHAR(20) | Không |  | CK |  |
| `memorial_person_id` | CHAR(36) | Có |  | L | person.id |
| `anniversary_year` | SMALLINT | Có |  | CK |  |
| `title` | VARCHAR(255) | Không |  |  |  |
| `description` | TEXT | Có |  |  |  |
| `start_at` | DATETIME | Không |  | IX |  |
| `end_at` | DATETIME | Có |  |  |  |
| `location` | VARCHAR(255) | Có |  |  |  |
| `hidden_at` | DATETIME | Có |  |  |  |
| `anniversary_key` | VARCHAR(41) (cột sinh) | Có |  | UQ |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

event_type: ANNIVERSARY, MEETING, WEDDING, OTHER. end_at sau start_at. ANNIVERSARY bắt buộc có memorial_person_id và anniversary_year. anniversary_key gồm người được giỗ và năm.

#### `event_participant`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `event_id` | CHAR(36) | Không |  | FK, IX | event.id |
| `user_id` | CHAR(36) | Không |  | L, IX | users.id |
| `rsvp_status` | VARCHAR(20) | Không |  | CK |  |
| `checked_in_at` | DATETIME | Có |  |  |  |
| `reminded_24h_at` | DATETIME | Có |  |  |  |
| `reminded_1h_at` | DATETIME | Có |  |  |  |
| `active_key` | VARCHAR(73) (cột sinh) | Có |  | UQ |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

rsvp_status: ATTENDING, NOT_ATTENDING, MAYBE (FR-55). active_key = event_id:user_id khi chưa xóa.

### Cộng đồng

#### `media`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `owner_type` | VARCHAR(30) | Không |  |  |  |
| `owner_id` | CHAR(36) | Có |  | IX |  |
| `storage_key` | VARCHAR(255) | Không |  | UQ |  |
| `original_name` | VARCHAR(255) | Có |  |  |  |
| `mime_type` | VARCHAR(100) | Không |  |  |  |
| `file_size` | BIGINT | Không |  | CK |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

file_size > 0. owner_id là tham chiếu logic đa hình theo owner_type.

#### `post`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `branch_id` | CHAR(36) | Có |  | L | branch.id |
| `author_id` | CHAR(36) | Không |  | L, IX | users.id |
| `post_type` | VARCHAR(20) | Không | 'NORMAL' | CK |  |
| `audience` | VARCHAR(20) | Không | 'FAMILY' | CK |  |
| `content` | TEXT | Không |  |  |  |
| `hidden_at` | DATETIME | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

post_type: NORMAL, NEWS. audience: FAMILY, BRANCH, DESCENDANTS (SRS-29).

#### `comment`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `post_id` | CHAR(36) | Không |  | FK, IX | post.id |
| `author_id` | CHAR(36) | Không |  | L | users.id |
| `parent_comment_id` | CHAR(36) | Có |  | FK | comment.id |
| `content` | TEXT | Không |  |  |  |
| `hidden_at` | DATETIME | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

Trả lời một cấp (SRS-30).

#### `reaction`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `post_id` | CHAR(36) | Không |  | FK, IX | post.id |
| `user_id` | CHAR(36) | Không |  | L | users.id |
| `reaction_type` | VARCHAR(20) | Không |  | CK |  |
| `active_key` | VARCHAR(73) (cột sinh) | Có |  | UQ |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

reaction_type: LIKE, LOVE, HAHA, SAD (SRS-29). active_key = post_id:user_id khi chưa xóa: mỗi người một cảm xúc còn hiệu lực trên một bài.

#### `announcement`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `branch_id` | CHAR(36) | Có |  | L | branch.id |
| `title` | VARCHAR(255) | Không |  |  |  |
| `content` | TEXT | Không |  |  |  |
| `is_pinned` | BOOLEAN | Không | FALSE |  |  |
| `pinned_at` | DATETIME | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

#### `notification`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `recipient_user_id` | CHAR(36) | Không |  | L, IX | users.id |
| `notification_type` | VARCHAR(40) | Không |  |  |  |
| `title` | VARCHAR(255) | Không |  |  |  |
| `body` | TEXT | Có |  |  |  |
| `payload` | JSON | Có |  |  |  |
| `is_read` | BOOLEAN | Không | FALSE |  |  |
| `read_at` | DATETIME | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

INDEX (recipient_user_id, created_at) (SRS-31).

#### `content_report`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `target_type` | VARCHAR(20) | Không |  | CK |  |
| `target_id` | CHAR(36) | Không |  | IX |  |
| `reporter_id` | CHAR(36) | Không |  | L | users.id |
| `reason` | TEXT | Không |  |  |  |
| `status` | VARCHAR(20) | Không | 'PENDING' | CK |  |
| `resolved_by` | CHAR(36) | Có |  | L | users.id |
| `resolved_at` | DATETIME | Có |  |  |  |
| `resolution_note` | TEXT | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

target_type: POST, COMMENT, EVENT, ANNOUNCEMENT (SRS-29). status: PENDING, HIDDEN, DISMISSED.

### Di sản / danh bạ

#### `heritage_document`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `media_id` | CHAR(36) | Không |  | L | media.id |
| `title` | VARCHAR(255) | Không |  |  |  |
| `description` | TEXT | Có |  |  |  |
| `year` | SMALLINT | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

Mỗi tài liệu trỏ một tệp.

#### `family_story`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `author_id` | CHAR(36) | Không |  | L | users.id |
| `title` | VARCHAR(255) | Không |  |  |  |
| `content` | TEXT | Không |  |  |  |
| `media_id` | CHAR(36) | Có |  | L | media.id |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

Ảnh là tùy chọn.

#### `outstanding_member`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `person_id` | CHAR(36) | Không |  | L, UQ | person.id |
| `reason` | TEXT | Không |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

Mỗi người chỉ được vinh danh một lần: UNIQUE person_id (FR-52).

#### `profession_profile`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `person_id` | CHAR(36) | Không |  | L, IX | person.id |
| `profession` | VARCHAR(150) | Không |  |  |  |
| `job_title` | VARCHAR(150) | Có |  |  |  |
| `workplace` | VARCHAR(255) | Có |  |  |  |
| `field` | VARCHAR(150) | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

person_id là tham chiếu logic sang module Genealogy. API đọc và ghi theo person, nên Service bảo đảm mỗi người có một hồ sơ còn hiệu lực.

#### `education_profile`

| Cột | Kiểu | NULL | Mặc định | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|---|
| `id` | CHAR(36) | Không |  | PK |  |
| `family_id` | CHAR(36) | Không |  | L, IX | family.id |
| `person_id` | CHAR(36) | Không |  | L, IX | person.id |
| `school` | VARCHAR(255) | Không |  |  |  |
| `major` | VARCHAR(150) | Có |  |  |  |
| `degree` | VARCHAR(100) | Có |  |  |  |
| `graduation_year` | SMALLINT | Có |  |  |  |
| `created_at` | DATETIME | Không |  |  |  |
| `updated_at` | DATETIME | Không |  |  |  |
| `created_by` | CHAR(36) | Có |  |  |  |
| `updated_by` | CHAR(36) | Có |  |  |  |
| `deleted_at` | DATETIME | Có |  |  |  |

person_id là tham chiếu logic sang module Genealogy. API đọc và ghi theo person, nên Service bảo đảm mỗi người có một hồ sơ còn hiệu lực.

## 4. Cột sinh và ràng buộc

### 4.1. Công thức cột sinh

MySQL không có chỉ mục UNIQUE theo điều kiện. Các cột dưới đây là `GENERATED ALWAYS AS (...) STORED`, trả `NULL` khi bản ghi không còn hiệu lực; UNIQUE bỏ qua `NULL`.

| Bảng | Cột | Công thức | Quy tắc |
|---|---|---|---|
| `users` | `email_active` | `IF(deleted_at IS NULL, email, NULL)` | Email duy nhất khi chưa xóa |
| `user_role` | `role_id_active` | `IF(deleted_at IS NULL, role_id, NULL)` | UNIQUE (`user_id`, `role_id_active`) |
| `member_verification` | `active_user_id` | `IF(deleted_at IS NULL AND status IN ('PENDING','APPROVED'), user_id, NULL)` | Mỗi người một dòng họ (FR-12) |
| `person` | `active_user_id` | `IF(deleted_at IS NULL, user_id, NULL)` | Mỗi tài khoản gắn một hồ sơ (FR-13) |
| `parent_child` | `pair_key` | `IF(deleted_at IS NULL, CONCAT(parent_id, ':', child_id), NULL)` | Không ghi trùng cặp cha mẹ và con |
| `parent_child` | `bio_role_key` | `IF(deleted_at IS NULL AND kind = 'BIOLOGICAL', CONCAT(child_id, ':', parent_role), NULL)` | Tối đa một cha ruột, một mẹ ruột |
| `death_report` | `pending_key` | `IF(deleted_at IS NULL AND status = 'PENDING', person_id, NULL)` | Mỗi người một báo mất đang chờ |
| `event` | `anniversary_key` | `IF(deleted_at IS NULL AND event_type = 'ANNIVERSARY', CONCAT(memorial_person_id, ':', anniversary_year), NULL)` | Mỗi năm một sự kiện giỗ |
| `event_participant` | `active_key` | `IF(deleted_at IS NULL, CONCAT(event_id, ':', user_id), NULL)` | Mỗi người một đăng ký cho một sự kiện |
| `reaction` | `active_key` | `IF(deleted_at IS NULL, CONCAT(post_id, ':', user_id), NULL)` | Mỗi người một cảm xúc trên một bài |

### 4.2. Ràng buộc CHECK

| Bảng | CHECK |
|---|---|
| `users` | `status IN ('ACTIVE','LOCKED')`; `status <> 'LOCKED' OR lock_reason IS NOT NULL` |
| `role` | `code IN ('MEMBER','SYSTEM_ADMIN')` |
| `member_verification` | `role IN ('MEMBER','BRANCH_ADMIN')`; `status IN ('PENDING','APPROVED','REJECTED','CANCELLED','REMOVED')`; `status <> 'REJECTED' OR reject_reason IS NOT NULL` |
| `person` | `gender IN ('MALE','FEMALE','OTHER')`; `is_deceased OR birth_date IS NOT NULL`; `death_date IS NULL OR birth_date IS NULL OR death_date >= birth_date`; `death_lunar_day BETWEEN 1 AND 30`; `death_lunar_month BETWEEN 1 AND 12` |
| `parent_child` | `parent_role IN ('FATHER','MOTHER')`; `kind IN ('BIOLOGICAL','ADOPTED','STEP')`; `parent_id <> child_id` |
| `marriage` | `status IN ('MARRIED','DIVORCED','WIDOWED')`; `person1_id <> person2_id` |
| `death_report` | `status IN ('PENDING','CONFIRMED','EXPIRED')` |
| `event` | `event_type IN ('ANNIVERSARY','MEETING','WEDDING','OTHER')`; `end_at IS NULL OR end_at > start_at`; `event_type <> 'ANNIVERSARY' OR (memorial_person_id IS NOT NULL AND anniversary_year IS NOT NULL)` |
| `event_participant` | `rsvp_status IN ('ATTENDING','NOT_ATTENDING','MAYBE')` |
| `media` | `file_size > 0` |
| `post` | `post_type IN ('NORMAL','NEWS')`; `audience IN ('FAMILY','BRANCH','DESCENDANTS')` |
| `reaction` | `reaction_type IN ('LIKE','LOVE','HAHA','SAD')` |
| `content_report` | `target_type IN ('POST','COMMENT','EVENT','ANNOUNCEMENT')`; `status IN ('PENDING','HIDDEN','DISMISSED')` |

### 4.3. Quy tắc kiểm tra ở tầng Service (SRS 7.4)

- Cha mẹ và con cùng dòng họ; không tạo vòng quan hệ (truy vấn tổ tiên đệ quy trước khi lưu).
- Mỗi người một hôn nhân `MARRIED`; mỗi dòng họ một Trưởng họ (`APPROVED`, `BRANCH_ADMIN`, `branch_id` là `NULL`).
- Tài khoản có vai trò `SYSTEM_ADMIN` không có bản ghi `member_verification` ở `PENDING`, `APPROVED`.
- Ngày giỗ âm lịch khớp kết quả quy đổi của `death_date` khi có cả hai.
- Tham chiếu logic (L) phải trỏ tới bản ghi còn hiệu lực, cùng `family_id`.

## 5. Kế hoạch migration (tuần 2)

Chạy bằng Flyway theo thứ tự V1 → V5. Migration đã gộp thì không sửa, muốn đổi thì viết tệp mới. `branch.origin_person_id`, `branch.head_person_id` và `person.branch_id` tham chiếu vòng nhau: tạo `family`, `branch`, `person` trước, rồi thêm khóa ngoại của `branch` tới `person` bằng `ALTER TABLE`. Người 2 và Người 3 cùng viết một tệp V2, Người 2 gộp trước khi mở PR.

| Tệp | Nội dung | Người viết |
|---|---|---|
| `V1__auth.sql` | 7 bảng auth (chưa có `member_verification`), 2 vai trò, khóa cấu hình ban đầu | Người 1 |
| `V2__genealogy.sql` | `family`, `branch`, `member_verification` | Người 2 |
| `V2__genealogy.sql` | 4 bảng `person`, `parent_child`, `marriage`, `death_report` | Người 3 |
| `V3__heritage_directory.sql` | 5 bảng di sản, danh bạ | Người 3 |
| `V4__community.sql` | 7 bảng cộng đồng | Người 6 |
| `V5__events.sql` | 2 bảng sự kiện | Người 5 |

### Dữ liệu mẫu

Tệp `R__seed_demo.sql`, chỉ dùng dữ liệu giả (email `@example.com`). Không tạo Quản trị viên (hệ thống tự tạo từ .env khi khởi động, FR-88). Gồm 2 dòng họ để thử cách ly dữ liệu; tài khoản Trưởng họ, Trưởng chi, Thành viên và tài khoản chưa vào họ; một dòng họ có ít nhất 3 đời, 2 chi, đủ quan hệ cha mẹ và hôn nhân; vài yêu cầu gia nhập, sự kiện giỗ và bài đăng. Hạn có trên `main`: Thứ 4 tuần 2.

# Thiết kế cơ sở dữ liệu – Website Cây Gia Phả Tương Tác

- Phiên bản: 0.2, theo SRS chương 7, ERD các module và business-rules.md.
- MySQL 8; UUID lưu `CHAR(36)`; thời gian lưu UTC.
- Tên bảng, cột `snake_case`; xóa mềm bằng `deleted_at`.
- 28 bảng. ERD tổng thể: `docs/diagrams/erd/erd-full.drawio`.

## 1. Phân nhóm

| Phân hệ | Bảng |
|---|---|
| Auth / quản trị (7) | `users`, `role`, `user_role`, `refresh_token`, `password_reset_code`, `audit_log`, `system_config` |
| Dòng họ / thành viên (7) | `family`, `branch`, `member_verification`, `person`, `parent_child`, `marriage`, `death_report` |
| Sự kiện (2) | `event`, `event_participant` |
| Cộng đồng (7) | `media`, `post`, `comment`, `reaction`, `announcement`, `notification`, `content_report` |
| Di sản / danh bạ (5) | `heritage_document`, `family_story`, `outstanding_member`, `profession_profile`, `education_profile` |

## 2. Quy tắc chung

1. Khóa ngoại vật lý chỉ dùng trong ranh giới module (ngoại lệ: `member_verification.user_id` tới `users`), `ON DELETE RESTRICT`.
2. Quan hệ chéo module là tham chiếu logic (L), kiểm tra ở tầng Service (SRS 7.2).
3. Cột sinh trả `NULL` khi bản ghi đã xóa mềm để UNIQUE chỉ áp dụng cho bản ghi còn hiệu lực.
4. Mọi truy vấn lọc theo `family_id`; `parent_child`, `marriage` lọc bằng cách nối sang `person` ở cả hai đầu (SRS-24).
5. Độ dài `VARCHAR` của các cột di sản, danh bạ mà ERD module chưa chốt là đề xuất.

## 3. Từ điển dữ liệu

Khóa: PK khóa chính, FK khóa ngoại, L tham chiếu logic, UQ duy nhất, IX chỉ mục, CK ràng buộc CHECK.

### Auth / quản trị

#### `users`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `email` | VARCHAR(255) | Không |  |  |
| `email_active` | VARCHAR(255) (cột sinh) | Có | UQ |  |
| `password_hash` | VARCHAR(100) | Không |  |  |
| `full_name` | VARCHAR(150) | Không |  |  |
| `search_name` | VARCHAR(150) | Không | IX |  |
| `phone` | VARCHAR(20) | Có |  |  |
| `date_of_birth` | DATE | Không |  |  |
| `status` | VARCHAR(20) | Không | CK |  |
| `lock_reason` | VARCHAR(255) | Có |  |  |
| `last_login_at` | DATETIME | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

status: ACTIVE, LOCKED. LOCKED bắt buộc có lock_reason. email_active = email khi chưa xóa mềm, ngược lại NULL.

#### `role`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `code` | VARCHAR(30) | Không | UQ |  |
| `name` | VARCHAR(100) | Không |  |  |
| `description` | VARCHAR(255) | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

code: MEMBER, SYSTEM_ADMIN.

#### `user_role`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `user_id` | CHAR(36) | Không | FK, UQ | users.id |
| `role_id` | CHAR(36) | Không | FK | role.id |
| `role_id_active` | CHAR(36) (cột sinh) | Có | UQ |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

UNIQUE (user_id, role_id_active); role_id_active = role_id khi chưa xóa mềm.

#### `refresh_token`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `user_id` | CHAR(36) | Không | FK, IX | users.id |
| `token_hash` | CHAR(64) | Không | UQ |  |
| `expires_at` | DATETIME | Không | IX |  |
| `revoked_at` | DATETIME | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

Chỉ lưu SHA-256 của token.

#### `password_reset_code`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `user_id` | CHAR(36) | Không | FK, IX | users.id |
| `code_hash` | VARCHAR(100) | Không |  |  |
| `expires_at` | DATETIME | Không |  |  |
| `failed_attempts` | TINYINT | Không |  |  |
| `used_at` | DATETIME | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

Mã dùng một lần, lưu BCrypt. failed_attempts mặc định 0.

#### `audit_log`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `actor_user_id` | CHAR(36) | Có | L, IX | users.id |
| `actor_role` | VARCHAR(20) | Có |  |  |
| `action` | VARCHAR(60) | Không | IX |  |
| `target_type` | VARCHAR(40) | Có |  |  |
| `target_id` | CHAR(36) | Có |  |  |
| `family_id` | CHAR(36) | Có | L | family.id |
| `ip_address` | VARCHAR(45) | Có |  |  |
| `detail` | JSON | Có |  |  |
| `created_at` | DATETIME | Không | IX |  |

Chỉ thêm, không sửa, không xóa (SRS-11).

#### `system_config`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `config_key` | VARCHAR(100) | Không | UQ |  |
| `config_value` | VARCHAR(500) | Không |  |  |
| `value_type` | VARCHAR(20) | Không |  |  |
| `description` | VARCHAR(255) | Không |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

membership.approval_mode: MANUAL (mặc định) hoặc FAMILY_HEAD_ONLY, áp dụng chung toàn hệ thống (FR-87, SRS-09).

### Dòng họ / thành viên

#### `family`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `name` | VARCHAR(150) | Không |  |  |
| `description` | TEXT | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

id đồng thời là mã xin gia nhập dòng họ.

#### `branch`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | FK, IX | family.id |
| `name` | VARCHAR(150) | Không |  |  |
| `parent_branch_id` | CHAR(36) | Có | FK, IX | branch.id |
| `origin_person_id` | CHAR(36) | Có | FK | person.id |
| `head_person_id` | CHAR(36) | Có | FK | person.id |
| `description` | TEXT | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

FK tới person thêm bằng ALTER TABLE sau khi tạo person.

#### `member_verification`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `user_id` | CHAR(36) | Không | FK, IX | users.id |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `branch_id` | CHAR(36) | Có | L | branch.id |
| `role` | VARCHAR(20) | Không | CK |  |
| `status` | VARCHAR(20) | Không | CK |  |
| `message` | VARCHAR(255) | Có |  |  |
| `reject_reason` | VARCHAR(255) | Có |  |  |
| `reviewed_by` | CHAR(36) | Có | L | users.id |
| `reviewed_at` | DATETIME | Có |  |  |
| `active_user_id` | CHAR(36) (cột sinh) | Có | UQ |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

role: MEMBER, BRANCH_ADMIN. status: PENDING, APPROVED, REJECTED, CANCELLED, REMOVED. active_user_id = user_id khi PENDING hoặc APPROVED và chưa xóa.

#### `person`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | FK, IX | family.id |
| `branch_id` | CHAR(36) | Có | FK, IX | branch.id |
| `full_name` | VARCHAR(150) | Không |  |  |
| `search_name` | VARCHAR(150) | Không | IX |  |
| `gender` | VARCHAR(10) | Không | CK |  |
| `birth_date` | DATE | Có |  |  |
| `birth_year` | SMALLINT | Có |  |  |
| `birthplace` | VARCHAR(255) | Có |  |  |
| `current_province` | VARCHAR(100) | Có |  |  |
| `current_address` | VARCHAR(255) | Có |  |  |
| `is_deceased` | BOOLEAN | Không |  |  |
| `death_date` | DATE | Có | CK |  |
| `death_time` | TIME | Có |  |  |
| `burial_place` | VARCHAR(255) | Có |  |  |
| `death_lunar_day` | TINYINT | Có | CK |  |
| `death_lunar_month` | TINYINT | Có | CK |  |
| `death_lunar_leap` | BOOLEAN | Không |  |  |
| `hold_anniversary` | BOOLEAN | Không |  |  |
| `avatar_media_id` | CHAR(36) | Có | L | media.id |
| `user_id` | CHAR(36) | Có | L | users.id |
| `active_user_id` | CHAR(36) (cột sinh) | Có | UQ |  |
| `note` | TEXT | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

gender: MALE, FEMALE, OTHER. Còn sống phải có birth_date. death_date không trước birth_date. Ngày âm 1–30, tháng 1–12. active_user_id = user_id khi chưa xóa.

#### `parent_child`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `parent_id` | CHAR(36) | Không | FK, IX | person.id |
| `child_id` | CHAR(36) | Không | FK, IX | person.id |
| `parent_role` | VARCHAR(10) | Không | CK |  |
| `kind` | VARCHAR(12) | Không | CK |  |
| `pair_key` | VARCHAR(73) (cột sinh) | Có | UQ |  |
| `bio_role_key` | VARCHAR(47) (cột sinh) | Có | UQ |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

parent_role: FATHER, MOTHER. kind: BIOLOGICAL, ADOPTED, STEP. parent_id khác child_id. Lọc family_id qua person (SRS-24).

#### `marriage`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `person1_id` | CHAR(36) | Không | FK, IX | person.id |
| `person2_id` | CHAR(36) | Không | FK, IX | person.id |
| `status` | VARCHAR(10) | Không | CK |  |
| `start_date` | DATE | Có |  |  |
| `end_date` | DATE | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

status: MARRIED, DIVORCED, WIDOWED. Hai người khác nhau. Service bảo đảm mỗi người chỉ một MARRIED.

#### `death_report`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | FK, IX | family.id |
| `person_id` | CHAR(36) | Không | FK, IX | person.id |
| `reporter_id` | CHAR(36) | Không | L | users.id |
| `confirmer_id` | CHAR(36) | Có | L | users.id |
| `death_date` | DATE | Không |  |  |
| `status` | VARCHAR(20) | Không | CK |  |
| `pending_key` | CHAR(36) (cột sinh) | Có | UQ |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

status: PENDING, CONFIRMED, EXPIRED (hết hạn sau 7 ngày). pending_key = person_id khi PENDING và chưa xóa (QT-30 đến QT-33).

### Sự kiện

#### `event`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `branch_id` | CHAR(36) | Có | L | branch.id |
| `event_type` | VARCHAR(20) | Không | CK |  |
| `memorial_person_id` | CHAR(36) | Có | L | person.id |
| `anniversary_year` | SMALLINT | Có | CK |  |
| `title` | VARCHAR(255) | Không |  |  |
| `description` | TEXT | Có |  |  |
| `start_at` | DATETIME | Không | IX |  |
| `end_at` | DATETIME | Có |  |  |
| `location` | VARCHAR(255) | Có |  |  |
| `hidden_at` | DATETIME | Có |  |  |
| `anniversary_key` | VARCHAR(41) (cột sinh) | Có | UQ |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

event_type: ANNIVERSARY, MEETING, WEDDING, OTHER. end_at sau start_at. ANNIVERSARY bắt buộc có memorial_person_id và anniversary_year. anniversary_key gồm người được giỗ và năm.

#### `event_participant`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `event_id` | CHAR(36) | Không | FK, IX | event.id |
| `user_id` | CHAR(36) | Không | L, IX | users.id |
| `rsvp_status` | VARCHAR(20) | Không | CK |  |
| `checked_in_at` | DATETIME | Có |  |  |
| `reminded_24h_at` | DATETIME | Có |  |  |
| `reminded_1h_at` | DATETIME | Có |  |  |
| `active_key` | VARCHAR(73) (cột sinh) | Có | UQ |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

rsvp_status: ATTENDING, NOT_ATTENDING, MAYBE (FR-55). active_key = event_id:user_id khi chưa xóa.

### Cộng đồng

#### `media`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `owner_type` | VARCHAR(30) | Không |  |  |
| `owner_id` | CHAR(36) | Có | IX |  |
| `storage_key` | VARCHAR(255) | Không | UQ |  |
| `original_name` | VARCHAR(255) | Có |  |  |
| `mime_type` | VARCHAR(100) | Không |  |  |
| `file_size` | BIGINT | Không | CK |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

file_size > 0. owner_id là tham chiếu logic đa hình theo owner_type.

#### `post`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `branch_id` | CHAR(36) | Có | L | branch.id |
| `author_id` | CHAR(36) | Không | L, IX | users.id |
| `post_type` | VARCHAR(20) | Không | CK |  |
| `audience` | VARCHAR(20) | Không | CK |  |
| `content` | TEXT | Không |  |  |
| `hidden_at` | DATETIME | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

post_type: NORMAL, NEWS. audience: FAMILY, BRANCH, DESCENDANTS (SRS-29).

#### `comment`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `post_id` | CHAR(36) | Không | FK, IX | post.id |
| `author_id` | CHAR(36) | Không | L | users.id |
| `parent_comment_id` | CHAR(36) | Có | FK | comment.id |
| `content` | TEXT | Không |  |  |
| `hidden_at` | DATETIME | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

Trả lời một cấp (SRS-30).

#### `reaction`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `post_id` | CHAR(36) | Không | FK, IX | post.id |
| `user_id` | CHAR(36) | Không | L | users.id |
| `reaction_type` | VARCHAR(20) | Không | CK |  |
| `active_post_user` | VARCHAR(73) (cột sinh) | Có | UQ |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

reaction_type: LIKE, LOVE, HAHA, SAD (SRS-29). Mỗi người một cảm xúc còn hiệu lực trên một bài.

#### `announcement`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `branch_id` | CHAR(36) | Có | L | branch.id |
| `title` | VARCHAR(255) | Không |  |  |
| `content` | TEXT | Không |  |  |
| `is_pinned` | BOOLEAN | Không |  |  |
| `pinned_at` | DATETIME | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

#### `notification`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `recipient_user_id` | CHAR(36) | Không | L, IX | users.id |
| `notification_type` | VARCHAR(40) | Không |  |  |
| `title` | VARCHAR(255) | Không |  |  |
| `body` | TEXT | Có |  |  |
| `payload` | JSON | Có |  |  |
| `is_read` | BOOLEAN | Không |  |  |
| `read_at` | DATETIME | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

INDEX (recipient_user_id, created_at) (SRS-31).

#### `content_report`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `target_type` | VARCHAR(20) | Không | CK |  |
| `target_id` | CHAR(36) | Không | IX |  |
| `reporter_id` | CHAR(36) | Không | L | users.id |
| `reason` | TEXT | Không |  |  |
| `status` | VARCHAR(20) | Không | CK |  |
| `resolved_by` | CHAR(36) | Có | L | users.id |
| `resolved_at` | DATETIME | Có |  |  |
| `resolution_note` | TEXT | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

target_type: POST, COMMENT, EVENT, ANNOUNCEMENT (SRS-29). status: PENDING, HIDDEN, DISMISSED.

### Di sản / danh bạ

#### `heritage_document`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `media_id` | CHAR(36) | Không | L | media.id |
| `title` | VARCHAR(255) | Không |  |  |
| `description` | TEXT | Có |  |  |
| `year` | SMALLINT | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

Mỗi tài liệu trỏ một tệp.

#### `family_story`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `author_id` | CHAR(36) | Không | L | users.id |
| `title` | VARCHAR(255) | Không |  |  |
| `content` | TEXT | Không |  |  |
| `media_id` | CHAR(36) | Có | L | media.id |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

Ảnh là tùy chọn.

#### `outstanding_member`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `person_id` | CHAR(36) | Không | L, UQ | person.id |
| `reason` | TEXT | Không |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

Mỗi người chỉ được vinh danh một lần: UNIQUE person_id (FR-52).

#### `profession_profile`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `person_id` | CHAR(36) | Không | L, IX | person.id |
| `profession` | VARCHAR(150) | Không |  |  |
| `job_title` | VARCHAR(150) | Có |  |  |
| `workplace` | VARCHAR(255) | Có |  |  |
| `field` | VARCHAR(150) | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

person_id là tham chiếu logic sang module Genealogy.

#### `education_profile`

| Cột | Kiểu | NULL | Khóa / chỉ mục | Tham chiếu |
|---|---|---|---|---|
| `id` | CHAR(36) | Không | PK |  |
| `family_id` | CHAR(36) | Không | L, IX | family.id |
| `person_id` | CHAR(36) | Không | L, IX | person.id |
| `school` | VARCHAR(255) | Không |  |  |
| `major` | VARCHAR(150) | Có |  |  |
| `degree` | VARCHAR(100) | Có |  |  |
| `graduation_year` | SMALLINT | Có |  |  |
| `created_at` | DATETIME | Không |  |  |
| `updated_at` | DATETIME | Không |  |  |
| `created_by` | CHAR(36) | Có |  |  |
| `updated_by` | CHAR(36) | Có |  |  |
| `deleted_at` | DATETIME | Có |  |  |

person_id là tham chiếu logic sang module Genealogy.

## 4. Kế hoạch migration (tuần 2)

Chạy bằng Flyway theo thứ tự V1 → V5. Migration đã gộp thì không sửa, muốn đổi thì viết tệp mới. Khóa ngoại vòng thêm bằng `ALTER TABLE` sau khi tạo đủ bảng.

| Tệp | Nội dung | Người viết |
|---|---|---|
| `V1__auth.sql` | 7 bảng auth, 2 vai trò, khóa cấu hình ban đầu | Người 1 |
| `V2__genealogy.sql` | `family`, `branch`, `member_verification` | Người 2 |
| `V2__genealogy.sql` | 4 bảng `person`, `parent_child`, `marriage`, `death_report` | Người 3 |
| `V3__heritage_directory.sql` | 5 bảng di sản, danh bạ | Người 3 |
| `V4__community.sql` | 7 bảng cộng đồng | Người 6 |
| `V5__events.sql` | 2 bảng sự kiện | Người 5 |

### Dữ liệu mẫu

Tệp `R__seed_demo.sql`, chỉ dùng dữ liệu giả (email `@example.com`). Gồm 2 dòng họ để thử cách ly dữ liệu; tài khoản Quản trị viên, Trưởng họ, Trưởng chi, Thành viên và tài khoản chưa vào họ; một dòng họ có ít nhất 3 đời, 2 chi, đủ quan hệ cha mẹ và hôn nhân; vài yêu cầu gia nhập, sự kiện giỗ và bài đăng. Hạn có trên `main`: Thứ 4 tuần 2.

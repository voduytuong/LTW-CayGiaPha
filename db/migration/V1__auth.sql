-- V1: 7 bảng tài khoản và quản trị (Người 1). Theo docs/database/database-design.md mục 3, 4.
-- Bảng member_verification nằm ở V2.
--
-- Mọi bảng từ V1 đến V5 dùng cùng collation utf8mb4_0900_ai_ci: khóa ngoại nối hai bảng
-- khác collation sẽ bị MySQL từ chối.
-- id, created_at, updated_at, created_by, updated_by do ứng dụng ghi (BaseEntity), thời gian theo UTC.

CREATE TABLE users (
  id CHAR(36) NOT NULL PRIMARY KEY,
  email VARCHAR(255) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  full_name VARCHAR(150) NOT NULL,
  search_name VARCHAR(150) NOT NULL,
  phone VARCHAR(20) NULL,
  date_of_birth DATE NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  lock_reason VARCHAR(255) NULL,
  last_login_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  -- NULL khi đã xóa mềm, nhờ vậy email của tài khoản đã xóa dùng lại được.
  email_active VARCHAR(255) GENERATED ALWAYS AS (IF(deleted_at IS NULL, email, NULL)) STORED,
  UNIQUE KEY uk_users_email_active (email_active),
  INDEX idx_users_search_name (search_name),
  CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE','LOCKED')),
  CONSTRAINT ck_users_lock_reason CHECK (status <> 'LOCKED' OR lock_reason IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE role (
  id CHAR(36) NOT NULL PRIMARY KEY,
  code VARCHAR(30) NOT NULL,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(255) NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  UNIQUE KEY uk_role_code (code),
  CONSTRAINT ck_role_code CHECK (code IN ('MEMBER','SYSTEM_ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_role (
  id CHAR(36) NOT NULL PRIMARY KEY,
  user_id CHAR(36) NOT NULL,
  role_id CHAR(36) NOT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  role_id_active CHAR(36) GENERATED ALWAYS AS (IF(deleted_at IS NULL, role_id, NULL)) STORED,
  UNIQUE KEY uk_user_role_active (user_id, role_id_active),
  CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES role(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Chỉ lưu SHA-256 (dạng hex) của refresh token.
CREATE TABLE refresh_token (
  id CHAR(36) NOT NULL PRIMARY KEY,
  user_id CHAR(36) NOT NULL,
  token_hash CHAR(64) NOT NULL,
  expires_at DATETIME NOT NULL,
  revoked_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  UNIQUE KEY uk_refresh_token_hash (token_hash),
  INDEX idx_refresh_token_user (user_id),
  INDEX idx_refresh_token_expires (expires_at),
  CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Mã dùng một lần, chỉ lưu băm BCrypt.
CREATE TABLE password_reset_code (
  id CHAR(36) NOT NULL PRIMARY KEY,
  user_id CHAR(36) NOT NULL,
  code_hash VARCHAR(100) NOT NULL,
  expires_at DATETIME NOT NULL,
  failed_attempts TINYINT NOT NULL DEFAULT 0,
  used_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  INDEX idx_password_reset_code_user (user_id),
  CONSTRAINT fk_password_reset_code_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Nhật ký chỉ thêm, không sửa, không xóa (FR-78) nên không có updated_at, deleted_at.
-- actor_user_id, target_id, family_id là tham chiếu logic, không đặt khóa ngoại.
CREATE TABLE audit_log (
  id CHAR(36) NOT NULL PRIMARY KEY,
  actor_user_id CHAR(36) NULL,
  actor_role VARCHAR(20) NULL,
  action VARCHAR(60) NOT NULL,
  target_type VARCHAR(40) NULL,
  target_id CHAR(36) NULL,
  family_id CHAR(36) NULL,
  ip_address VARCHAR(45) NULL,
  detail JSON NULL,
  created_at DATETIME NOT NULL,
  INDEX idx_audit_log_actor (actor_user_id),
  INDEX idx_audit_log_action (action),
  INDEX idx_audit_log_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE system_config (
  id CHAR(36) NOT NULL PRIMARY KEY,
  config_key VARCHAR(100) NOT NULL,
  config_value VARCHAR(500) NOT NULL,
  value_type VARCHAR(20) NOT NULL,
  description VARCHAR(255) NOT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  UNIQUE KEY uk_system_config_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Dữ liệu ban đầu. Không có tài khoản nào: Quản trị viên đầu tiên tạo từ biến môi trường (FR-88).
INSERT INTO role (id, code, name, description, created_at, updated_at) VALUES
  ('8f1c7a10-0000-4000-8000-000000000001', 'MEMBER', 'Thành viên',
   'Vai trò mặc định của mọi tài khoản đăng ký', UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  ('8f1c7a10-0000-4000-8000-000000000002', 'SYSTEM_ADMIN', 'Quản trị viên',
   'Quản lý tài khoản, cấu hình, nhật ký và sao lưu của hệ thống', UTC_TIMESTAMP(), UTC_TIMESTAMP());

INSERT INTO system_config (id, config_key, config_value, value_type, description, created_at, updated_at) VALUES
  ('8f1c7a20-0000-4000-8000-000000000001', 'app.name', 'Cây gia phả', 'STRING',
   'Tên ứng dụng hiển thị trên giao diện', UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  ('8f1c7a20-0000-4000-8000-000000000002', 'upload.max_image_mb', '5', 'INTEGER',
   'Dung lượng tối đa của một ảnh, tính bằng MB', UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  ('8f1c7a20-0000-4000-8000-000000000003', 'upload.allowed_image_types', 'jpg,png,webp', 'STRING',
   'Các định dạng ảnh được tải lên, cách nhau bằng dấu phẩy', UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  ('8f1c7a20-0000-4000-8000-000000000004', 'membership.approval_mode', 'MANUAL', 'STRING',
   'Ai được duyệt yêu cầu gia nhập: MANUAL (Trưởng họ hoặc Trưởng chi), FAMILY_HEAD_ONLY (chỉ Trưởng họ)',
   UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  ('8f1c7a20-0000-4000-8000-000000000005', 'auth.access_token_minutes', '15', 'INTEGER',
   'Thời hạn của access token, tính bằng phút', UTC_TIMESTAMP(), UTC_TIMESTAMP()),
  ('8f1c7a20-0000-4000-8000-000000000006', 'auth.refresh_token_days', '7', 'INTEGER',
   'Thời hạn của refresh token, tính bằng ngày', UTC_TIMESTAMP(), UTC_TIMESTAMP());

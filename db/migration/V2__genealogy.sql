-- V2: phần family, branch, member_verification (Người 2).
-- 4 bảng person, parent_child, marriage, death_report của Người 3 thêm vào cuối tệp,
-- sau đó mới ALTER TABLE branch thêm khóa ngoại origin_person_id, head_person_id.

CREATE TABLE family (
  id CHAR(36) NOT NULL PRIMARY KEY,
  name VARCHAR(150) NOT NULL,
  description TEXT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE branch (
  id CHAR(36) NOT NULL PRIMARY KEY,
  family_id CHAR(36) NOT NULL,
  name VARCHAR(150) NOT NULL,
  parent_branch_id CHAR(36) NULL,
  origin_person_id CHAR(36) NULL,
  head_person_id CHAR(36) NULL,
  description TEXT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  INDEX idx_branch_family (family_id),
  INDEX idx_branch_parent (parent_branch_id),
  CONSTRAINT fk_branch_family FOREIGN KEY (family_id) REFERENCES family(id) ON DELETE RESTRICT,
  CONSTRAINT fk_branch_parent FOREIGN KEY (parent_branch_id) REFERENCES branch(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE member_verification (
  id CHAR(36) NOT NULL PRIMARY KEY,
  user_id CHAR(36) NOT NULL,
  family_id CHAR(36) NOT NULL,
  branch_id CHAR(36) NULL,
  role VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  message VARCHAR(255) NULL,
  reject_reason VARCHAR(255) NULL,
  reviewed_by CHAR(36) NULL,
  reviewed_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  active_user_id CHAR(36) GENERATED ALWAYS AS
    (CASE WHEN deleted_at IS NULL AND status IN ('PENDING','APPROVED') THEN user_id END) STORED,
  UNIQUE KEY uk_mv_active_user (active_user_id),
  INDEX idx_mv_user (user_id),
  INDEX idx_mv_family (family_id),
  CONSTRAINT fk_mv_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT ck_mv_role CHECK (role IN ('MEMBER','BRANCH_ADMIN')),
  CONSTRAINT ck_mv_status CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED','REMOVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

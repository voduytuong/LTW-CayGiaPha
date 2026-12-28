-- V2: phần family, branch, member_verification (Người 2).
-- 4 bảng person, parent_child, marriage, death_report của Người 3 thêm vào cuối tệp,
-- sau đó mới ALTER TABLE branch thêm khóa ngoại origin_person_id, head_person_id.

CREATE TABLE family (
  id CHAR(36) NOT NULL PRIMARY KEY,
  name VARCHAR(150) NOT NULL,
  description TEXT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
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
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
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
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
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
  CONSTRAINT ck_mv_status CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED','REMOVED')),
  CONSTRAINT ck_mv_reject CHECK (status <> 'REJECTED' OR reject_reason IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Người 3 gửi Quân ghép sau family, branch và member_verification trong V2.
-- Thêm FK origin_person_id, head_person_id của branch sau khối này.

CREATE TABLE person (
  id CHAR(36) NOT NULL PRIMARY KEY,
  family_id CHAR(36) NOT NULL,
  branch_id CHAR(36) NULL,
  full_name VARCHAR(150) NOT NULL,
  search_name VARCHAR(150) NOT NULL,
  gender VARCHAR(10) NOT NULL,
  birth_date DATE NULL,
  birth_year SMALLINT NULL,
  birthplace VARCHAR(255) NULL,
  current_province VARCHAR(100) NULL,
  current_address VARCHAR(255) NULL,
  is_deceased BOOLEAN NOT NULL DEFAULT FALSE,
  death_date DATE NULL,
  death_time TIME NULL,
  burial_place VARCHAR(255) NULL,
  death_lunar_day TINYINT NULL,
  death_lunar_month TINYINT NULL,
  death_lunar_leap BOOLEAN NOT NULL DEFAULT FALSE,
  hold_anniversary BOOLEAN NOT NULL DEFAULT FALSE,
  avatar_media_id CHAR(36) NULL,
  user_id CHAR(36) NULL,
  note TEXT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  active_user_id CHAR(36) GENERATED ALWAYS AS (IF(deleted_at IS NULL, user_id, NULL)) STORED,
  INDEX idx_person_family_id (family_id),
  INDEX idx_person_branch_id (branch_id),
  INDEX idx_person_search_name (search_name),
  UNIQUE KEY uk_person_active_user_id (active_user_id),
  CONSTRAINT fk_person_family_id FOREIGN KEY (family_id) REFERENCES family(id) ON DELETE RESTRICT,
  CONSTRAINT fk_person_branch_id FOREIGN KEY (branch_id) REFERENCES branch(id) ON DELETE RESTRICT,
  CONSTRAINT ck_person_gender CHECK (gender IN ('MALE','FEMALE','OTHER')),
  CONSTRAINT ck_person_living_birth_date CHECK (is_deceased OR birth_date IS NOT NULL),
  CONSTRAINT ck_person_death_after_birth CHECK (death_date IS NULL OR birth_date IS NULL OR death_date >= birth_date),
  CONSTRAINT ck_person_death_lunar_day CHECK (death_lunar_day BETWEEN 1 AND 30),
  CONSTRAINT ck_person_death_lunar_month CHECK (death_lunar_month BETWEEN 1 AND 12)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE parent_child (
  id CHAR(36) NOT NULL PRIMARY KEY,
  parent_id CHAR(36) NOT NULL,
  child_id CHAR(36) NOT NULL,
  parent_role VARCHAR(10) NOT NULL,
  kind VARCHAR(12) NOT NULL DEFAULT 'BIOLOGICAL',
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  pair_key VARCHAR(73) GENERATED ALWAYS AS (IF(deleted_at IS NULL, CONCAT(parent_id, ':', child_id), NULL)) STORED,
  bio_role_key VARCHAR(47) GENERATED ALWAYS AS (IF(deleted_at IS NULL AND kind = 'BIOLOGICAL', CONCAT(child_id, ':', parent_role), NULL)) STORED,
  INDEX idx_parent_child_parent_id (parent_id),
  INDEX idx_parent_child_child_id (child_id),
  UNIQUE KEY uk_parent_child_pair_key (pair_key),
  UNIQUE KEY uk_parent_child_bio_role_key (bio_role_key),
  CONSTRAINT fk_parent_child_parent_id FOREIGN KEY (parent_id) REFERENCES person(id) ON DELETE RESTRICT,
  CONSTRAINT fk_parent_child_child_id FOREIGN KEY (child_id) REFERENCES person(id) ON DELETE RESTRICT,
  CONSTRAINT ck_parent_child_parent_role CHECK (parent_role IN ('FATHER','MOTHER')),
  CONSTRAINT ck_parent_child_kind CHECK (kind IN ('BIOLOGICAL','ADOPTED','STEP')),
  CONSTRAINT ck_parent_child_distinct_persons CHECK (parent_id <> child_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE marriage (
  id CHAR(36) NOT NULL PRIMARY KEY,
  person1_id CHAR(36) NOT NULL,
  person2_id CHAR(36) NOT NULL,
  status VARCHAR(10) NOT NULL DEFAULT 'MARRIED',
  start_date DATE NULL,
  end_date DATE NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  INDEX idx_marriage_person1_id (person1_id),
  INDEX idx_marriage_person2_id (person2_id),
  CONSTRAINT fk_marriage_person1_id FOREIGN KEY (person1_id) REFERENCES person(id) ON DELETE RESTRICT,
  CONSTRAINT fk_marriage_person2_id FOREIGN KEY (person2_id) REFERENCES person(id) ON DELETE RESTRICT,
  CONSTRAINT ck_marriage_status CHECK (status IN ('MARRIED','DIVORCED','WIDOWED')),
  CONSTRAINT ck_marriage_distinct_persons CHECK (person1_id <> person2_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE death_report (
  id CHAR(36) NOT NULL PRIMARY KEY,
  family_id CHAR(36) NOT NULL,
  person_id CHAR(36) NOT NULL,
  reporter_id CHAR(36) NOT NULL,
  confirmer_id CHAR(36) NULL,
  death_date DATE NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  pending_key CHAR(36) GENERATED ALWAYS AS (IF(deleted_at IS NULL AND status = 'PENDING', person_id, NULL)) STORED,
  INDEX idx_death_report_family_id (family_id),
  INDEX idx_death_report_person_id (person_id),
  UNIQUE KEY uk_death_report_pending_key (pending_key),
  CONSTRAINT fk_death_report_family_id FOREIGN KEY (family_id) REFERENCES family(id) ON DELETE RESTRICT,
  CONSTRAINT fk_death_report_person_id FOREIGN KEY (person_id) REFERENCES person(id) ON DELETE RESTRICT,
  CONSTRAINT ck_death_report_status CHECK (status IN ('PENDING','CONFIRMED','EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE branch
  ADD CONSTRAINT fk_branch_origin_person FOREIGN KEY (origin_person_id)
    REFERENCES person(id) ON DELETE RESTRICT,
  ADD CONSTRAINT fk_branch_head_person FOREIGN KEY (head_person_id)
    REFERENCES person(id) ON DELETE RESTRICT;

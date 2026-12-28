-- V3: Di sản và danh bạ (FR-45 đến FR-53).
-- Các liên kết sang family, person, users và media là tham chiếu logic.
-- Service kiểm tra phạm vi dòng họ và hiệu lực của bản ghi được tham chiếu.

CREATE TABLE heritage_document (
  id CHAR(36) NOT NULL PRIMARY KEY,
  family_id CHAR(36) NOT NULL,
  media_id CHAR(36) NOT NULL,
  title VARCHAR(255) NOT NULL,
  description TEXT NULL,
  `year` SMALLINT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  INDEX idx_heritage_document_family_id (family_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE family_story (
  id CHAR(36) NOT NULL PRIMARY KEY,
  family_id CHAR(36) NOT NULL,
  author_id CHAR(36) NOT NULL,
  title VARCHAR(255) NOT NULL,
  content TEXT NOT NULL,
  media_id CHAR(36) NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  INDEX idx_family_story_family_id (family_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- FR-52: mỗi người chỉ được vinh danh một lần.
CREATE TABLE outstanding_member (
  id CHAR(36) NOT NULL PRIMARY KEY,
  family_id CHAR(36) NOT NULL,
  person_id CHAR(36) NOT NULL,
  reason TEXT NOT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  INDEX idx_outstanding_member_family_id (family_id),
  UNIQUE KEY uk_outstanding_member_person_id (person_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Service bảo đảm mỗi người chỉ có một hồ sơ còn hiệu lực cho mỗi loại.
CREATE TABLE profession_profile (
  id CHAR(36) NOT NULL PRIMARY KEY,
  family_id CHAR(36) NOT NULL,
  person_id CHAR(36) NOT NULL,
  profession VARCHAR(150) NOT NULL,
  job_title VARCHAR(150) NULL,
  workplace VARCHAR(255) NULL,
  field VARCHAR(150) NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  INDEX idx_profession_profile_family_id (family_id),
  INDEX idx_profession_profile_person_id (person_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE education_profile (
  id CHAR(36) NOT NULL PRIMARY KEY,
  family_id CHAR(36) NOT NULL,
  person_id CHAR(36) NOT NULL,
  school VARCHAR(255) NOT NULL,
  major VARCHAR(150) NULL,
  degree VARCHAR(100) NULL,
  graduation_year SMALLINT NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  created_by CHAR(36) NULL,
  updated_by CHAR(36) NULL,
  deleted_at DATETIME NULL,
  INDEX idx_education_profile_family_id (family_id),
  INDEX idx_education_profile_person_id (person_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

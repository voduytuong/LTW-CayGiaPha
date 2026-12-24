-- V2: Gia pha, dong ho, thanh vien va quan he
-- Family/branch/person duoc tao truoc; FK vong cua branch/person them o cuoi.
SET NAMES utf8mb4;
SET time_zone = '+00:00';

CREATE TABLE family (
    id CHAR(36) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_family_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE person (
    id CHAR(36) NOT NULL,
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
    active_user_id CHAR(36)
        GENERATED ALWAYS AS (CASE WHEN deleted_at IS NULL AND user_id IS NOT NULL THEN user_id ELSE NULL END) STORED,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_person_active_user (active_user_id),
    KEY idx_person_family (family_id),
    KEY idx_person_branch (branch_id),
    KEY idx_person_search_name (search_name),
    CONSTRAINT chk_person_gender CHECK (gender IN ('MALE','FEMALE','OTHER')),
    CONSTRAINT chk_person_death_after_birth CHECK (birth_date IS NULL OR death_date IS NULL OR death_date >= birth_date),
    CONSTRAINT chk_person_lunar_day CHECK (death_lunar_day IS NULL OR death_lunar_day BETWEEN 1 AND 30),
    CONSTRAINT chk_person_lunar_month CHECK (death_lunar_month IS NULL OR death_lunar_month BETWEEN 1 AND 12)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE branch (
    id CHAR(36) NOT NULL,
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
    PRIMARY KEY (id),
    KEY idx_branch_family (family_id),
    KEY idx_branch_parent (parent_branch_id),
    KEY idx_branch_origin_person (origin_person_id),
    KEY idx_branch_head_person (head_person_id),
    CONSTRAINT fk_branch_family FOREIGN KEY (family_id) REFERENCES family(id) ON DELETE RESTRICT,
    CONSTRAINT fk_branch_parent FOREIGN KEY (parent_branch_id) REFERENCES branch(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE member_verification (
    id CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    message VARCHAR(255) NULL,
    reject_reason VARCHAR(255) NULL,
    reviewed_by CHAR(36) NULL,
    reviewed_at DATETIME NULL,
    active_user_id CHAR(36)
        GENERATED ALWAYS AS (CASE WHEN deleted_at IS NULL AND status IN ('PENDING','APPROVED') THEN user_id ELSE NULL END) STORED,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_member_verification_active_user (active_user_id),
    KEY idx_member_verification_family_status (family_id, status),
    KEY idx_member_verification_branch (branch_id),
    CONSTRAINT fk_member_verification_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_member_verification_role CHECK (role IN ('MEMBER','BRANCH_ADMIN')),
    CONSTRAINT chk_member_verification_status CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED','REMOVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE parent_child (
    id CHAR(36) NOT NULL,
    parent_id CHAR(36) NOT NULL,
    child_id CHAR(36) NOT NULL,
    parent_role VARCHAR(10) NOT NULL,
    kind VARCHAR(12) NOT NULL DEFAULT 'BIOLOGICAL',
    pair_key VARCHAR(73)
        GENERATED ALWAYS AS (CASE WHEN deleted_at IS NULL THEN CONCAT(parent_id, ':', child_id) ELSE NULL END) STORED,
    bio_role_key VARCHAR(80)
        GENERATED ALWAYS AS (CASE WHEN deleted_at IS NULL AND kind = 'BIOLOGICAL' THEN CONCAT(child_id, ':', parent_role) ELSE NULL END) STORED,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_parent_child_pair (pair_key),
    UNIQUE KEY uq_parent_child_bio_role (bio_role_key),
    KEY idx_parent_child_child (child_id),
    CONSTRAINT fk_parent_child_parent FOREIGN KEY (parent_id) REFERENCES person(id) ON DELETE RESTRICT,
    CONSTRAINT fk_parent_child_child FOREIGN KEY (child_id) REFERENCES person(id) ON DELETE RESTRICT,
    CONSTRAINT chk_parent_child_not_self CHECK (parent_id <> child_id),
    CONSTRAINT chk_parent_child_role CHECK (parent_role IN ('FATHER','MOTHER')),
    CONSTRAINT chk_parent_child_kind CHECK (kind IN ('BIOLOGICAL','ADOPTED','STEP'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE marriage (
    id CHAR(36) NOT NULL,
    person1_id CHAR(36) NOT NULL,
    person2_id CHAR(36) NOT NULL,
    status VARCHAR(10) NOT NULL,
    start_date DATE NULL,
    end_date DATE NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_marriage_person1 (person1_id),
    KEY idx_marriage_person2 (person2_id),
    CONSTRAINT fk_marriage_person1 FOREIGN KEY (person1_id) REFERENCES person(id) ON DELETE RESTRICT,
    CONSTRAINT fk_marriage_person2 FOREIGN KEY (person2_id) REFERENCES person(id) ON DELETE RESTRICT,
    CONSTRAINT chk_marriage_different_people CHECK (person1_id <> person2_id),
    CONSTRAINT chk_marriage_status CHECK (status IN ('MARRIED','DIVORCED','WIDOWED')),
    CONSTRAINT chk_marriage_dates CHECK (end_date IS NULL OR start_date IS NULL OR end_date >= start_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE death_report (
    id CHAR(36) NOT NULL,
    person_id CHAR(36) NOT NULL,
    reporter_user_id CHAR(36) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    confirmed_by CHAR(36) NULL,
    confirmed_at DATETIME NULL,
    reason TEXT NOT NULL,
    pending_person_id CHAR(36)
        GENERATED ALWAYS AS (CASE WHEN deleted_at IS NULL AND status = 'PENDING' THEN person_id ELSE NULL END) STORED,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_death_report_pending_person (pending_person_id),
    KEY idx_death_report_status (status),
    CONSTRAINT fk_death_report_person FOREIGN KEY (person_id) REFERENCES person(id) ON DELETE RESTRICT,
    CONSTRAINT chk_death_report_status CHECK (status IN ('PENDING','CONFIRMED','REJECTED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Bo sung FK vong sau khi person va branch da ton tai.
ALTER TABLE person
    ADD CONSTRAINT fk_person_branch FOREIGN KEY (branch_id) REFERENCES branch(id) ON DELETE RESTRICT;
ALTER TABLE branch
    ADD CONSTRAINT fk_branch_origin_person FOREIGN KEY (origin_person_id) REFERENCES person(id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_branch_head_person FOREIGN KEY (head_person_id) REFERENCES person(id) ON DELETE RESTRICT;

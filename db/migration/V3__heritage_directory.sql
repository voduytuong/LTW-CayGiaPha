-- V3: Di san va danh ba
-- family_id va media_id/author_id la tham chieu logic qua ranh gioi module.
SET NAMES utf8mb4;
SET time_zone = '+00:00';

CREATE TABLE heritage_document (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    media_id CHAR(36) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NULL,
    document_type VARCHAR(50) NOT NULL DEFAULT 'OTHER',
    document_date DATE NULL,
    reference_code VARCHAR(100) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_heritage_document_family (family_id),
    KEY idx_heritage_document_media (media_id),
    KEY idx_heritage_document_type (document_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE family_story (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    media_id CHAR(36) NULL,
    author_id CHAR(36) NOT NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_family_story_family (family_id),
    KEY idx_family_story_author (author_id),
    KEY idx_family_story_media (media_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE outstanding_member (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    person_id CHAR(36) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NULL,
    achievement_date DATE NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_outstanding_member_person (person_id),
    KEY idx_outstanding_member_family (family_id),
    CONSTRAINT fk_outstanding_member_person FOREIGN KEY (person_id) REFERENCES person(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE profession_profile (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    person_id CHAR(36) NOT NULL,
    profession VARCHAR(150) NOT NULL,
    position VARCHAR(150) NULL,
    workplace VARCHAR(255) NULL,
    field VARCHAR(150) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_profession_profile_person (person_id),
    KEY idx_profession_profile_family (family_id),
    CONSTRAINT fk_profession_profile_person FOREIGN KEY (person_id) REFERENCES person(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE education_profile (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    person_id CHAR(36) NOT NULL,
    school VARCHAR(255) NOT NULL,
    major VARCHAR(150) NULL,
    degree VARCHAR(100) NULL,
    graduation_year SMALLINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_education_profile_person (person_id),
    KEY idx_education_profile_family (family_id),
    CONSTRAINT fk_education_profile_person FOREIGN KEY (person_id) REFERENCES person(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

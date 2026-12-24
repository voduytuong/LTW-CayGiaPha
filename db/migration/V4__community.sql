-- V4: Cong dong, media, thong bao va kiem duyet
-- family/user/owner la tham chieu logic; FK vat ly trong module community.
SET NAMES utf8mb4;
SET time_zone = '+00:00';

CREATE TABLE media (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    owner_type VARCHAR(30) NOT NULL,
    owner_id CHAR(36) NULL,
    storage_key VARCHAR(255) NOT NULL,
    original_name VARCHAR(255) NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_media_storage_key (storage_key),
    KEY idx_media_family (family_id),
    KEY idx_media_owner (owner_type, owner_id),
    CONSTRAINT chk_media_file_size CHECK (file_size > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE post (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NULL,
    author_id CHAR(36) NOT NULL,
    post_type VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    audience VARCHAR(20) NOT NULL DEFAULT 'FAMILY',
    content TEXT NOT NULL,
    hidden_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_post_family_created (family_id, created_at),
    KEY idx_post_author (author_id),
    CONSTRAINT chk_post_type CHECK (post_type IN ('NORMAL','NEWS')),
    CONSTRAINT chk_post_audience CHECK (audience IN ('FAMILY','BRANCH','DESCENDANTS'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE comment (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    post_id CHAR(36) NOT NULL,
    author_id CHAR(36) NOT NULL,
    parent_comment_id CHAR(36) NULL,
    content TEXT NOT NULL,
    hidden_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_comment_post_created (post_id, created_at),
    KEY idx_comment_parent (parent_comment_id),
    CONSTRAINT fk_comment_post FOREIGN KEY (post_id) REFERENCES post(id) ON DELETE RESTRICT,
    CONSTRAINT fk_comment_parent FOREIGN KEY (parent_comment_id) REFERENCES comment(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE reaction (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    post_id CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    reaction_type VARCHAR(20) NOT NULL,
    active_post_user VARCHAR(73)
        GENERATED ALWAYS AS (CASE WHEN deleted_at IS NULL THEN CONCAT(post_id, ':', user_id) ELSE NULL END) STORED,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_reaction_active_post_user (active_post_user),
    KEY idx_reaction_post (post_id),
    CONSTRAINT fk_reaction_post FOREIGN KEY (post_id) REFERENCES post(id) ON DELETE RESTRICT,
    CONSTRAINT chk_reaction_type CHECK (reaction_type IN ('LIKE','LOVE','HAHA','SAD'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE announcement (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    is_pinned BOOLEAN NOT NULL DEFAULT FALSE,
    pinned_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_announcement_family_created (family_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE notification (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    recipient_user_id CHAR(36) NOT NULL,
    notification_type VARCHAR(40) NOT NULL,
    title VARCHAR(255) NOT NULL,
    body TEXT NULL,
    payload JSON NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_notification_recipient_created (recipient_user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE content_report (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id CHAR(36) NOT NULL,
    reporter_id CHAR(36) NOT NULL,
    reason TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    resolved_by CHAR(36) NULL,
    resolved_at DATETIME NULL,
    resolution_note TEXT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY idx_content_report_family_status (family_id, status),
    KEY idx_content_report_target (target_type, target_id),
    CONSTRAINT chk_content_report_target CHECK (target_type IN ('POST','COMMENT','EVENT','ANNOUNCEMENT')),
    CONSTRAINT chk_content_report_status CHECK (status IN ('PENDING','HIDDEN','DISMISSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- V4__community.sql
-- Phân hệ Cộng đồng, Thông báo tức thời, Tải tệp và Kiểm duyệt (7 bảng)
-- Khớp docs/database/database-design.md (v0.3) và Phụ lục A SRS (SRS-29, SRS-30, SRS-31)
-- MySQL 8.4, utf8mb4 (utf8mb4_0900_ai_ci đồng nhất V1, V2), thời gian UTC, xóa mềm bằng deleted_at.
-- Lưu ý: Chỉ đặt khóa ngoại vật lý trong cùng module (ON DELETE RESTRICT);
--        tham chiếu sang family, branch, users là tham chiếu logic, kiểm tra ở tầng Service.

-- 1. Tệp đính kèm dùng chung (ảnh bài đăng, ảnh đại diện, ảnh sự kiện, tài liệu PDF di sản)
CREATE TABLE media (
    id            CHAR(36)     NOT NULL,
    family_id     CHAR(36)     NOT NULL,
    owner_type    VARCHAR(30)  NOT NULL,
    owner_id      CHAR(36)     NULL,
    storage_key   VARCHAR(255) NOT NULL,
    original_name VARCHAR(255) NULL,
    mime_type     VARCHAR(100) NOT NULL,
    file_size     BIGINT       NOT NULL,
    created_at    DATETIME     NOT NULL,
    updated_at    DATETIME     NOT NULL,
    created_by    CHAR(36)     NULL,
    updated_by    CHAR(36)     NULL,
    deleted_at    DATETIME     NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_media_storage_key (storage_key),
    INDEX idx_media_family_id (family_id),
    INDEX idx_media_owner_id (owner_id),
    CONSTRAINT ck_media_file_size CHECK (file_size > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 2. Bài đăng trên bảng tin dòng họ (FR-65, FR-66, SRS-29)
CREATE TABLE post (
    id         CHAR(36)    NOT NULL,
    family_id  CHAR(36)    NOT NULL,
    branch_id  CHAR(36)    NULL,
    author_id  CHAR(36)    NOT NULL,
    post_type  VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    audience   VARCHAR(20) NOT NULL DEFAULT 'FAMILY',
    content    TEXT        NOT NULL,
    hidden_at  DATETIME    NULL,
    created_at DATETIME    NOT NULL,
    updated_at DATETIME    NOT NULL,
    created_by CHAR(36)    NULL,
    updated_by CHAR(36)    NULL,
    deleted_at DATETIME    NULL,

    PRIMARY KEY (id),
    INDEX idx_post_family_id (family_id),
    INDEX idx_post_author_id (author_id),
    CONSTRAINT ck_post_type CHECK (post_type IN ('NORMAL', 'NEWS')),
    CONSTRAINT ck_post_audience CHECK (audience IN ('FAMILY', 'BRANCH', 'DESCENDANTS'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 3. Bình luận và trả lời bình luận một cấp (FR-67, SRS-30)
CREATE TABLE comment (
    id                CHAR(36) NOT NULL,
    family_id         CHAR(36) NOT NULL,
    post_id           CHAR(36) NOT NULL,
    author_id         CHAR(36) NOT NULL,
    parent_comment_id CHAR(36) NULL,
    content           TEXT     NOT NULL,
    hidden_at         DATETIME NULL,
    created_at        DATETIME NOT NULL,
    updated_at        DATETIME NOT NULL,
    created_by        CHAR(36) NULL,
    updated_by        CHAR(36) NULL,
    deleted_at        DATETIME NULL,

    PRIMARY KEY (id),
    INDEX idx_comment_family_id (family_id),
    INDEX idx_comment_post_id (post_id),
    INDEX idx_comment_parent_id (parent_comment_id),
    CONSTRAINT fk_comment_post
        FOREIGN KEY (post_id) REFERENCES post (id) ON DELETE RESTRICT,
    CONSTRAINT fk_comment_parent
        FOREIGN KEY (parent_comment_id) REFERENCES comment (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 4. Cảm xúc bài đăng (FR-68, SRS-29)
-- Cột sinh active_key bảo đảm mỗi người chỉ có 1 cảm xúc còn hiệu lực trên mỗi bài
CREATE TABLE reaction (
    id            CHAR(36)    NOT NULL,
    family_id     CHAR(36)    NOT NULL,
    post_id       CHAR(36)    NOT NULL,
    user_id       CHAR(36)    NOT NULL,
    reaction_type VARCHAR(20) NOT NULL,
    active_key    VARCHAR(73) GENERATED ALWAYS AS (
        IF(deleted_at IS NULL, CONCAT(post_id, ':', user_id), NULL)
    ) STORED,
    created_at    DATETIME    NOT NULL,
    updated_at    DATETIME    NOT NULL,
    created_by    CHAR(36)    NULL,
    updated_by    CHAR(36)    NULL,
    deleted_at    DATETIME    NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_reaction_active_key (active_key),
    INDEX idx_reaction_family_id (family_id),
    INDEX idx_reaction_post_id (post_id),
    CONSTRAINT fk_reaction_post
        FOREIGN KEY (post_id) REFERENCES post (id) ON DELETE RESTRICT,
    CONSTRAINT ck_reaction_type CHECK (reaction_type IN ('LIKE', 'LOVE', 'HAHA', 'SAD'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 5. Thông báo chính thức của dòng họ / chi (FR-69)
CREATE TABLE announcement (
    id         CHAR(36)     NOT NULL,
    family_id  CHAR(36)     NOT NULL,
    branch_id  CHAR(36)     NULL,
    title      VARCHAR(255) NOT NULL,
    content    TEXT         NOT NULL,
    is_pinned  BOOLEAN      NOT NULL DEFAULT FALSE,
    pinned_at  DATETIME     NULL,
    created_at DATETIME     NOT NULL,
    updated_at DATETIME     NOT NULL,
    created_by CHAR(36)     NULL,
    updated_by CHAR(36)     NULL,
    deleted_at DATETIME     NULL,

    PRIMARY KEY (id),
    INDEX idx_announcement_family_id (family_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 6. Thông báo cá nhân và nguồn gửi bù SSE (FR-71 đến FR-74, SRS-31)
CREATE TABLE notification (
    id                CHAR(36)     NOT NULL,
    family_id         CHAR(36)     NOT NULL,
    recipient_user_id CHAR(36)     NOT NULL,
    notification_type VARCHAR(40)  NOT NULL,
    title             VARCHAR(255) NOT NULL,
    body              TEXT         NULL,
    payload           JSON         NULL,
    is_read           BOOLEAN      NOT NULL DEFAULT FALSE,
    read_at           DATETIME     NULL,
    created_at        DATETIME     NOT NULL,
    updated_at        DATETIME     NOT NULL,
    created_by        CHAR(36)     NULL,
    updated_by        CHAR(36)     NULL,
    deleted_at        DATETIME     NULL,

    PRIMARY KEY (id),
    INDEX idx_notification_family_id (family_id),
    INDEX idx_notification_recipient_created (recipient_user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 7. Báo cáo nội dung vi phạm và kiểm duyệt (FR-70, FR-76, FR-85, SRS-29, SRS-35)
CREATE TABLE content_report (
    id              CHAR(36)    NOT NULL,
    family_id       CHAR(36)    NOT NULL,
    target_type     VARCHAR(20) NOT NULL,
    target_id       CHAR(36)    NOT NULL,
    reporter_id     CHAR(36)    NOT NULL,
    reason          TEXT        NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    resolved_by     CHAR(36)    NULL,
    resolved_at     DATETIME    NULL,
    resolution_note TEXT        NULL,
    created_at      DATETIME    NOT NULL,
    updated_at      DATETIME    NOT NULL,
    created_by      CHAR(36)    NULL,
    updated_by      CHAR(36)    NULL,
    deleted_at      DATETIME    NULL,

    PRIMARY KEY (id),
    INDEX idx_content_report_family_id (family_id),
    INDEX idx_content_report_target_id (target_id),
    CONSTRAINT ck_content_report_target_type
        CHECK (target_type IN ('POST', 'COMMENT', 'EVENT', 'ANNOUNCEMENT')),
    CONSTRAINT ck_content_report_status
        CHECK (status IN ('PENDING', 'HIDDEN', 'DISMISSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

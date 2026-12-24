-- V5: Su kien va nguoi tham gia
-- family/person/user la tham chieu logic qua ranh gioi module.
SET NAMES utf8mb4;
SET time_zone = '+00:00';

CREATE TABLE event (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NULL,
    event_type VARCHAR(20) NOT NULL,
    memorial_person_id CHAR(36) NULL,
    anniversary_year SMALLINT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NULL,
    start_at DATETIME NOT NULL,
    end_at DATETIME NULL,
    location VARCHAR(255) NULL,
    hidden_at DATETIME NULL,
    anniversary_key VARCHAR(78)
        GENERATED ALWAYS AS (
            CASE WHEN deleted_at IS NULL AND event_type = 'ANNIVERSARY'
                 THEN CONCAT(family_id, ':', memorial_person_id, ':', anniversary_year)
                 ELSE NULL END
        ) STORED,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_event_anniversary (anniversary_key),
    KEY idx_event_family_start (family_id, start_at),
    KEY idx_event_branch_start (branch_id, start_at),
    CONSTRAINT chk_event_type CHECK (event_type IN ('ANNIVERSARY','MEETING','WEDDING','OTHER')),
    CONSTRAINT chk_event_end_after_start CHECK (end_at IS NULL OR end_at > start_at),
    CONSTRAINT chk_event_anniversary_person CHECK (event_type <> 'ANNIVERSARY' OR memorial_person_id IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE event_participant (
    id CHAR(36) NOT NULL,
    family_id CHAR(36) NOT NULL,
    event_id CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    rsvp_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    checked_in_at DATETIME NULL,
    reminded_24h_at DATETIME NULL,
    reminded_1h_at DATETIME NULL,
    active_key VARCHAR(73)
        GENERATED ALWAYS AS (CASE WHEN deleted_at IS NULL THEN CONCAT(event_id, ':', user_id) ELSE NULL END) STORED,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by CHAR(36) NULL,
    updated_by CHAR(36) NULL,
    deleted_at DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_event_participant_active (active_key),
    KEY idx_event_participant_user (user_id),
    CONSTRAINT fk_event_participant_event FOREIGN KEY (event_id) REFERENCES event(id) ON DELETE RESTRICT,
    CONSTRAINT chk_event_participant_rsvp CHECK (rsvp_status IN ('PENDING','GOING','NOT_GOING','ATTENDED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

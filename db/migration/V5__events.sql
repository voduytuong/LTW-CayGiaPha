-- Sự kiện và người tham dự (FR-54 đến FR-58, FR-64).
-- family_id, branch_id, memorial_person_id, user_id là tham chiếu logic sang module khác.

CREATE TABLE event (
    id                 CHAR(36)     NOT NULL,
    family_id          CHAR(36)     NOT NULL,
    branch_id          CHAR(36)     NULL,
    event_type         VARCHAR(20)  NOT NULL,
    memorial_person_id CHAR(36)     NULL,
    anniversary_year   SMALLINT     NULL,
    title              VARCHAR(255) NOT NULL,
    description        TEXT         NULL,
    start_at           DATETIME     NOT NULL,
    end_at             DATETIME     NULL,
    location           VARCHAR(255) NULL,
    hidden_at          DATETIME     NULL,
    anniversary_key    VARCHAR(41) GENERATED ALWAYS AS (
        IF(deleted_at IS NULL AND event_type = 'ANNIVERSARY',
           CONCAT(memorial_person_id, ':', anniversary_year), NULL)
    ) STORED,
    created_at         DATETIME     NOT NULL,
    updated_at         DATETIME     NOT NULL,
    created_by         CHAR(36)     NULL,
    updated_by         CHAR(36)     NULL,
    deleted_at         DATETIME     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_anniversary_key (anniversary_key),
    KEY idx_event_family_id (family_id),
    KEY idx_event_start_at (start_at),
    CONSTRAINT ck_event_type
        CHECK (event_type IN ('ANNIVERSARY', 'MEETING', 'WEDDING', 'OTHER')),
    CONSTRAINT ck_event_time CHECK (end_at IS NULL OR end_at > start_at),
    CONSTRAINT ck_event_anniversary CHECK (
        event_type <> 'ANNIVERSARY'
        OR (memorial_person_id IS NOT NULL AND anniversary_year IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE event_participant (
    id              CHAR(36)    NOT NULL,
    family_id       CHAR(36)    NOT NULL,
    event_id        CHAR(36)    NOT NULL,
    user_id         CHAR(36)    NOT NULL,
    rsvp_status     VARCHAR(20) NOT NULL,
    checked_in_at   DATETIME    NULL,
    reminded_24h_at DATETIME    NULL,
    reminded_1h_at  DATETIME    NULL,
    active_key      VARCHAR(73) GENERATED ALWAYS AS (
        IF(deleted_at IS NULL, CONCAT(event_id, ':', user_id), NULL)
    ) STORED,
    created_at      DATETIME    NOT NULL,
    updated_at      DATETIME    NOT NULL,
    created_by      CHAR(36)    NULL,
    updated_by      CHAR(36)    NULL,
    deleted_at      DATETIME    NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_participant_active_key (active_key),
    KEY idx_event_participant_family_id (family_id),
    KEY idx_event_participant_event_id (event_id),
    KEY idx_event_participant_user_id (user_id),
    CONSTRAINT fk_participant_event
        FOREIGN KEY (event_id) REFERENCES event (id) ON DELETE RESTRICT,
    CONSTRAINT ck_participant_status
        CHECK (rsvp_status IN ('ATTENDING', 'NOT_ATTENDING', 'MAYBE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

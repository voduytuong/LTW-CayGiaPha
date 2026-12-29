package com.giapha.modules.community.entity;

/** Danh mục loại thông báo liên module theo FR-72 và docs/requirements/notification-types.md. */
public enum NotificationType {

    JOIN_REQUEST_CREATED,
    JOIN_REQUEST_APPROVED,
    JOIN_REQUEST_REJECTED,
    DEATH_REPORT_SUBMITTED,
    DEATH_REPORT_RESOLVED,
    EVENT_REMINDER_24H,
    EVENT_REMINDER_1H,
    ANNIVERSARY_UPCOMING,
    POST_COMMENTED,
    COMMENT_REPLIED,
    ANNOUNCEMENT_PUBLISHED,
    CONTENT_REPORT_CREATED,
    CONTENT_REPORT_RESOLVED,
    CONTENT_MODERATED
}

package com.giapha.modules.community.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Thông báo cá nhân gửi tới từng tài khoản và nguồn gửi bù SSE (FR-71, FR-72, SRS-31). */
@Entity
@Table(name = "notification")
public class Notification extends BaseEntity {

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "recipient_user_id", nullable = false, updatable = false)
    private UUID recipientUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, updatable = false, length = 40)
    private NotificationType notificationType;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "body", columnDefinition = "text")
    private String body;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload")
    private Map<String, Object> payload;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification() {
    }

    public Notification(UUID familyId, UUID recipientUserId, NotificationType notificationType,
                        String title, String body, Map<String, Object> payload) {
        this.familyId = familyId;
        this.recipientUserId = recipientUserId;
        this.notificationType = notificationType;
        this.title = title;
        this.body = body;
        this.payload = payload == null ? null : new LinkedHashMap<>(payload);
        this.read = false;
    }

    /** Đánh dấu thông báo là đã đọc; gọi lại trên bản ghi đã đọc sẽ giữ nguyên thời điểm đọc cũ. */
    public void markRead(Instant now) {
        if (!this.read) {
            this.read = true;
            this.readAt = now.truncatedTo(ChronoUnit.SECONDS);
        }
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public UUID getRecipientUserId() {
        return recipientUserId;
    }

    public NotificationType getNotificationType() {
        return notificationType;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public boolean isRead() {
        return read;
    }

    public Instant getReadAt() {
        return readAt;
    }
}

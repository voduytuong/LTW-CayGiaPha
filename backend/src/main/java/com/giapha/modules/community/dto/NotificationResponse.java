package com.giapha.modules.community.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.giapha.modules.community.entity.Notification;
import com.giapha.modules.community.entity.NotificationType;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Thông báo cá nhân trả về theo schema NotificationResponse trong community-events.yaml. */
public record NotificationResponse(
        UUID id,
        NotificationType notificationType,
        String title,
        String body,
        Map<String, Object> payload,
        @JsonProperty("isRead") boolean isRead,
        Instant readAt,
        Instant createdAt) {

    public static NotificationResponse from(Notification notification) {
        Map<String, Object> safePayload = notification.getPayload() == null
                ? null
                : Collections.unmodifiableMap(new LinkedHashMap<>(notification.getPayload()));
        return new NotificationResponse(
                notification.getId(),
                notification.getNotificationType(),
                notification.getTitle(),
                notification.getBody(),
                safePayload,
                notification.isRead(),
                notification.getReadAt(),
                notification.getCreatedAt());
    }
}

package com.giapha.modules.community.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.modules.community.api.NotificationCommand;
import com.giapha.modules.community.dto.NotificationResponse;
import com.giapha.modules.community.entity.Notification;
import com.giapha.modules.community.entity.NotificationType;
import com.giapha.modules.community.repository.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Danh sách thông báo, số chưa đọc, đánh dấu đã đọc và hiện thực {@link NotificationCommand} (FR-71, FR-72). */
@Service
public class NotificationService implements NotificationCommand {

    private static final int MAX_TITLE_LENGTH = 255;

    private final NotificationRepository notificationRepository;
    private final Clock clock;

    public NotificationService(NotificationRepository notificationRepository, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> list(boolean unreadOnly, int page, int size) {
        UUID userId = CurrentUser.require().userId();
        Pageable pageable = PageRequest.of(page, size);
        Page<Notification> result = unreadOnly
                ? notificationRepository.findByRecipientUserIdAndReadFalseAndDeletedAtIsNullOrderByCreatedAtDesc(
                        userId, pageable)
                : notificationRepository.findByRecipientUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
                        userId, pageable);
        return result.map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        UUID userId = CurrentUser.require().userId();
        return notificationRepository.countByRecipientUserIdAndReadFalseAndDeletedAtIsNull(userId);
    }

    @Transactional
    public void markRead(UUID notificationId) {
        UUID userId = CurrentUser.require().userId();
        Notification notification = notificationRepository.findByIdAndDeletedAtIsNull(notificationId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        if (!notification.getRecipientUserId().equals(userId)) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        if (!notification.isRead()) {
            notification.markRead(clock.instant());
            notificationRepository.saveAndFlush(notification);
        }
    }

    @Transactional
    public void markAllRead() {
        UUID userId = CurrentUser.require().userId();
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        notificationRepository.markAllRead(userId, now);
    }

    @Override
    @Transactional
    public UUID create(UUID familyId, UUID recipientUserId, NotificationType type,
                       String title, String body, Map<String, Object> payload) {
        Objects.requireNonNull(familyId, "familyId không được null");
        Objects.requireNonNull(recipientUserId, "recipientUserId không được null");
        Objects.requireNonNull(type, "notificationType không được null");
        String safeTitle = normalizeTitle(title);

        Notification saved = notificationRepository.saveAndFlush(
                new Notification(familyId, recipientUserId, type, safeTitle, blankToNull(body), payload));
        return saved.getId();
    }

    @Override
    @Transactional
    public void createBulk(UUID familyId, Collection<UUID> recipientUserIds, NotificationType type,
                           String title, String body, Map<String, Object> payload) {
        if (recipientUserIds == null || recipientUserIds.isEmpty()) {
            return;
        }
        Objects.requireNonNull(familyId, "familyId không được null");
        Objects.requireNonNull(type, "notificationType không được null");
        String safeTitle = normalizeTitle(title);
        String normalizedBody = blankToNull(body);

        Set<UUID> uniqueRecipients = new LinkedHashSet<>();
        for (UUID recipientId : recipientUserIds) {
            if (recipientId != null) {
                uniqueRecipients.add(recipientId);
            }
        }
        if (uniqueRecipients.isEmpty()) {
            return;
        }
        List<Notification> batch = uniqueRecipients.stream()
                .map(recipientId -> new Notification(familyId, recipientId, type, safeTitle, normalizedBody, payload))
                .toList();
        notificationRepository.saveAllAndFlush(batch);
    }

    private static String normalizeTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Tiêu đề thông báo không được trống");
        }
        String trimmed = title.trim();
        return trimmed.length() <= MAX_TITLE_LENGTH ? trimmed : trimmed.substring(0, MAX_TITLE_LENGTH);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

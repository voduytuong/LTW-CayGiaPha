package com.giapha.modules.community.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.modules.community.api.NotificationCommand;
import com.giapha.modules.community.dto.NotificationResponse;
import com.giapha.modules.community.entity.Notification;
import com.giapha.modules.community.entity.NotificationType;
import com.giapha.modules.community.realtime.RealtimeEvent;
import com.giapha.modules.community.repository.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Danh sách thông báo, số chưa đọc, đánh dấu đã đọc, gửi bù SSE và hiện thực {@link NotificationCommand} (FR-71 đến FR-74). */
@Service
public class NotificationService implements NotificationCommand {

    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_REPLAY_BATCH = 100;

    private final NotificationRepository notificationRepository;
    private final Clock clock;
    private final ApplicationEventPublisher eventPublisher;

    public NotificationService(NotificationRepository notificationRepository, Clock clock,
                               ApplicationEventPublisher eventPublisher) {
        this.notificationRepository = notificationRepository;
        this.clock = clock;
        this.eventPublisher = eventPublisher;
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
        return unreadCountForUser(CurrentUser.require().userId());
    }

    @Transactional(readOnly = true)
    public long unreadCountForUser(UUID userId) {
        return notificationRepository.countByRecipientUserIdAndReadFalseAndDeletedAtIsNull(userId);
    }

    /** Lấy danh sách thông báo bị lỡ sau {@code lastEventId} cho chính người dùng (SRS-31). */
    @Transactional(readOnly = true)
    public List<NotificationResponse> findMissedForReplay(UUID userId, String lastEventId) {
        if (lastEventId == null || lastEventId.isBlank()) {
            return List.of();
        }
        UUID anchorId;
        try {
            anchorId = UUID.fromString(lastEventId.trim());
        } catch (IllegalArgumentException ex) {
            return List.of();
        }
        Optional<Notification> anchor = notificationRepository.findByIdAndRecipientUserIdAndDeletedAtIsNull(
                anchorId, userId);
        if (anchor.isEmpty() || anchor.get().getCreatedAt() == null) {
            return List.of();
        }
        return notificationRepository.findMissedAfter(
                        userId,
                        anchor.get().getCreatedAt(),
                        anchor.get().getId(),
                        PageRequest.of(0, MAX_REPLAY_BATCH))
                .stream()
                .map(NotificationResponse::from)
                .toList();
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
            eventPublisher.publishEvent(new RealtimeEvent.UnreadCountChanged(userId));
        }
    }

    @Transactional
    public void markAllRead() {
        UUID userId = CurrentUser.require().userId();
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        int updated = notificationRepository.markAllRead(userId, now);
        if (updated > 0) {
            eventPublisher.publishEvent(new RealtimeEvent.UnreadCountChanged(userId));
        }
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
        eventPublisher.publishEvent(
                new RealtimeEvent.NotificationCreated(recipientUserId, NotificationResponse.from(saved)));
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
        List<Notification> savedBatch = notificationRepository.saveAllAndFlush(batch);
        for (Notification saved : savedBatch) {
            eventPublisher.publishEvent(
                    new RealtimeEvent.NotificationCreated(saved.getRecipientUserId(), NotificationResponse.from(saved)));
        }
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

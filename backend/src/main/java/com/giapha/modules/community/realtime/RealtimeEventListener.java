package com.giapha.modules.community.realtime;

import com.giapha.modules.community.repository.NotificationRepository;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Chỉ đẩy sự kiện SSE sau khi giao dịch CSDL đã xác nhận ({@link TransactionPhase#AFTER_COMMIT}).
 * Nếu giao dịch nghiệp vụ bị hoàn tác thì không có thông báo nào được gửi ra trình duyệt.
 */
@Component
public class RealtimeEventListener {

    private static final Logger log = LoggerFactory.getLogger(RealtimeEventListener.class);

    private final SseEmitterRegistry registry;
    private final NotificationRepository notificationRepository;

    public RealtimeEventListener(SseEmitterRegistry registry, NotificationRepository notificationRepository) {
        this.registry = registry;
        this.notificationRepository = notificationRepository;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onNotificationCreated(RealtimeEvent.NotificationCreated event) {
        UUID userId = event.recipientUserId();
        if (registry.activeConnectionCount(userId) == 0) {
            return;
        }
        try {
            registry.sendToUser(userId, "notification", event.notification().id().toString(), event.notification());
            pushUnreadCount(userId);
        } catch (RuntimeException ex) {
            log.warn("Không đẩy được thông báo SSE cho user {}: {}", userId, ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onUnreadCountChanged(RealtimeEvent.UnreadCountChanged event) {
        UUID userId = event.recipientUserId();
        if (registry.activeConnectionCount(userId) == 0) {
            return;
        }
        try {
            pushUnreadCount(userId);
        } catch (RuntimeException ex) {
            log.warn("Không đẩy được số chưa đọc SSE cho user {}: {}", userId, ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onMembershipChanged(RealtimeEvent.MembershipChanged event) {
        UUID userId = event.recipientUserId();
        if (registry.activeConnectionCount(userId) == 0) {
            return;
        }
        registry.sendToUser(userId, "membership-changed", null, event.payload());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPendingCountChanged(RealtimeEvent.PendingCountChanged event) {
        UUID userId = event.recipientUserId();
        if (registry.activeConnectionCount(userId) == 0) {
            return;
        }
        registry.sendToUser(
                userId,
                "pending-count",
                null,
                Map.of("joinRequestCount", event.joinRequestCount(), "deathReportCount", event.deathReportCount()));
    }

    private void pushUnreadCount(UUID userId) {
        long unreadCount = notificationRepository.countByRecipientUserIdAndReadFalseAndDeletedAtIsNull(userId);
        registry.sendToUser(userId, "unread-count", null, Map.of("unreadCount", unreadCount));
    }
}

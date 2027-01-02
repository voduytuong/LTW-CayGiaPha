package com.giapha.modules.community.realtime;

import com.giapha.common.exception.ApiException;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.auth.entity.UserStatus;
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
 * Nếu tài khoản người nhận đã bị khóa thì đóng ngay kết nối SSE đang mở và không đẩy dữ liệu (NFR-23).
 */
@Component
public class RealtimeEventListener {

    private static final Logger log = LoggerFactory.getLogger(RealtimeEventListener.class);

    private final SseEmitterRegistry registry;
    private final NotificationRepository notificationRepository;
    private final UserQuery userQuery;

    public RealtimeEventListener(SseEmitterRegistry registry, NotificationRepository notificationRepository,
                                 UserQuery userQuery) {
        this.registry = registry;
        this.notificationRepository = notificationRepository;
        this.userQuery = userQuery;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onNotificationCreated(RealtimeEvent.NotificationCreated event) {
        UUID userId = event.recipientUserId();
        if (!canDeliverTo(userId)) {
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
        if (!canDeliverTo(userId)) {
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
        if (!canDeliverTo(userId)) {
            return;
        }
        registry.sendToUser(userId, "membership-changed", null, event.payload());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPendingCountChanged(RealtimeEvent.PendingCountChanged event) {
        UUID userId = event.recipientUserId();
        if (!canDeliverTo(userId)) {
            return;
        }
        registry.sendToUser(
                userId,
                "pending-count",
                null,
                Map.of("joinRequestCount", event.joinRequestCount(), "deathReportCount", event.deathReportCount()));
    }

    private boolean canDeliverTo(UUID userId) {
        if (registry.activeConnectionCount(userId) == 0) {
            return false;
        }
        try {
            if (userQuery.getStatus(userId) != UserStatus.ACTIVE) {
                registry.disconnectUser(userId);
                return false;
            }
            return true;
        } catch (ApiException ex) {
            registry.disconnectUser(userId);
            return false;
        }
    }

    private void pushUnreadCount(UUID userId) {
        long unreadCount = notificationRepository.countByRecipientUserIdAndReadFalseAndDeletedAtIsNull(userId);
        registry.sendToUser(userId, "unread-count", null, Map.of("unreadCount", unreadCount));
    }
}

package com.giapha.modules.community.realtime;

import com.giapha.modules.community.dto.NotificationResponse;
import java.util.Map;
import java.util.UUID;

/**
 * Các sự kiện nội bộ để đẩy qua luồng SSE sau khi giao dịch CSDL đã xác nhận (FR-73, SRS-36).
 */
public sealed interface RealtimeEvent {

    UUID recipientUserId();

    /** Thông báo mới đã được lưu trong CSDL. */
    record NotificationCreated(UUID recipientUserId, NotificationResponse notification) implements RealtimeEvent {
    }

    /** Số thông báo chưa đọc thay đổi (khi đánh dấu đã đọc hoặc đọc tất cả). */
    record UnreadCountChanged(UUID recipientUserId) implements RealtimeEvent {
    }

    /** Tư cách thành viên thay đổi (được duyệt hoặc bị từ chối gia nhập – FR-75). */
    record MembershipChanged(UUID recipientUserId, Map<String, Object> payload) implements RealtimeEvent {
    }

    /** Số yêu cầu gia nhập và báo mất đang chờ thay đổi (chỉ gửi Trưởng chi, Trưởng họ – SRS-36). */
    record PendingCountChanged(UUID recipientUserId, long joinRequestCount, long deathReportCount)
            implements RealtimeEvent {
    }
}

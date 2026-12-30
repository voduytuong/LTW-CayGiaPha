package com.giapha.modules.community.api;

import com.giapha.modules.community.entity.NotificationType;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Giao diện tạo thông báo dùng chung cho các module khác (auth, genealogy, events, community).
 * Không module nào tự lưu bảng notification hoặc tự mở kết nối SSE (CONTRIBUTING.md mục 3).
 */
public interface NotificationCommand {

    /**
     * Tạo một thông báo cho một người nhận; gọi trong giao dịch nghiệp vụ.
     *
     * @param familyId        mã dòng họ liên quan
     * @param recipientUserId mã tài khoản người nhận
     * @param type            loại thông báo theo docs/requirements/notification-types.md
     * @param title           tiêu đề ngắn gọn (tối đa 255 ký tự)
     * @param body            nội dung chi tiết, có thể null
     * @param payload         dữ liệu JSON để điều hướng (không chứa thông tin nhạy cảm), có thể null
     */
    UUID create(UUID familyId, UUID recipientUserId, NotificationType type,
                String title, String body, Map<String, Object> payload);

    /** Tạo cùng một thông báo cho nhiều người nhận (tự bỏ mã null và mã trùng). */
    void createBulk(UUID familyId, Collection<UUID> recipientUserIds, NotificationType type,
                    String title, String body, Map<String, Object> payload);
}

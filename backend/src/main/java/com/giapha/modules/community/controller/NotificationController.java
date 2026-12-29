package com.giapha.modules.community.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.common.web.PageResponse;
import com.giapha.modules.community.dto.NotificationResponse;
import com.giapha.modules.community.service.NotificationService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Thông báo cá nhân và số chưa đọc cho chuông (FR-71). Tên hàm trùng operationId trong community-events.yaml. */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public PageResponse<NotificationResponse> listNotifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Số trang phải lớn hơn hoặc bằng 0")
            @Max(value = 1_000_000, message = "Số trang quá lớn") int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "Kích thước trang tối thiểu là 1")
            @Max(value = 100, message = "Kích thước trang tối đa là 100") int size) {
        return PageResponse.of(notificationService.list(unreadOnly, page, size));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> getUnreadNotificationCount() {
        return ApiResponse.ok(Map.of("unreadCount", notificationService.unreadCount()));
    }

    @PatchMapping("/{id}/read")
    public ApiResponse<Void> markNotificationRead(@PathVariable UUID id) {
        notificationService.markRead(id);
        return ApiResponse.ok(null);
    }

    @PatchMapping("/read-all")
    public ApiResponse<Void> markAllNotificationsRead() {
        notificationService.markAllRead();
        return ApiResponse.ok(null);
    }
}

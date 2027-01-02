package com.giapha.modules.community.controller;

import com.giapha.common.exception.ApiException;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.web.ApiError;
import com.giapha.common.web.ApiResponse;
import com.giapha.modules.community.dto.NotificationResponse;
import com.giapha.modules.community.dto.StreamTicketResponse;
import com.giapha.modules.community.realtime.SseEmitterRegistry;
import com.giapha.modules.community.realtime.StreamTicketService;
import com.giapha.modules.community.service.NotificationService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Cấp vé kết nối SSE và mở luồng Server-Sent Events nhận thông báo tức thời (FR-73, FR-74, NFR-23).
 * Tên hàm trùng operationId trong docs/openapi/community-events.yaml.
 */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationStreamController {

    private final StreamTicketService ticketService;
    private final SseEmitterRegistry emitterRegistry;
    private final NotificationService notificationService;

    public NotificationStreamController(StreamTicketService ticketService, SseEmitterRegistry emitterRegistry,
                                        NotificationService notificationService) {
        this.ticketService = ticketService;
        this.emitterRegistry = emitterRegistry;
        this.notificationService = notificationService;
    }

    @PostMapping("/stream-tickets")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<StreamTicketResponse> issueStreamTicket() {
        UUID userId = CurrentUser.require().userId();
        return ApiResponse.ok(ticketService.issueTicket(userId));
    }

    @GetMapping("/stream")
    public SseEmitter openNotificationStream(
            @RequestParam(name = "ticket", required = false) String ticket,
            @RequestParam(name = "lastEventId", required = false) String lastEventIdParam,
            @RequestHeader(name = "Last-Event-ID", required = false) String lastEventIdHeader,
            HttpServletResponse response) {
        // Kiểm tra vé trước khi mở SseEmitter để lỗi 401/403 trả về JSON chuẩn (kể cả khi Accept là text/event-stream).
        UUID userId = ticketService.validateTicket(ticket);

        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, must-revalidate");

        SseEmitter emitter = emitterRegistry.register(userId);
        try {
            emitter.send(SseEmitter.event().comment("connected"));
        } catch (IOException | IllegalStateException ex) {
            emitterRegistry.remove(userId, emitter);
            return emitter;
        }

        // Gửi bù các thông báo bị lỡ theo thứ tự thời gian tạo (SRS-31).
        String effectiveLastEventId = (lastEventIdParam != null && !lastEventIdParam.isBlank())
                ? lastEventIdParam
                : lastEventIdHeader;
        List<NotificationResponse> missed = notificationService.findMissedForReplay(userId, effectiveLastEventId);
        for (NotificationResponse item : missed) {
            if (!emitterRegistry.sendToEmitter(userId, emitter, "notification", item.id().toString(), item)) {
                return emitter;
            }
        }

        long unreadCount = notificationService.unreadCountForUser(userId);
        emitterRegistry.sendToEmitter(userId, emitter, "unread-count", null, Map.of("unreadCount", unreadCount));
        return emitter;
    }

    /** Bảo đảm lỗi 401/403 khi mở luồng SSE luôn trả JSON ngay cả khi trình duyệt gửi Accept: text/event-stream. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Void>> handleStreamApiError(ApiException ex) {
        return ResponseEntity.status(ex.getCode().status())
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResponse.fail(new ApiError(ex.getCode().name(), ex.getMessage(), ex.getDetails())));
    }
}

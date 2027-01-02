package com.giapha.modules.community.realtime;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Bộ đăng ký kết nối {@link SseEmitter} theo từng người dùng trong bộ nhớ (FR-73, NFR-11, NFR-23).
 * Luôn gỡ kết nối khi hoàn tất, quá hạn hoặc lỗi gửi và giới hạn số kết nối mỗi tài khoản để tránh rò rỉ bộ nhớ.
 */
@Component
public class SseEmitterRegistry {

    /** Thời gian sống tối đa một kết nối SSE: 15 phút (SRS mục 5.6). */
    public static final long DEFAULT_TIMEOUT_MS = 15L * 60L * 1000L;
    /** Số kết nối tối đa trên cùng một tài khoản (chống chiếm dụng kết nối). */
    public static final int MAX_CONNECTIONS_PER_USER = 10;

    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<SseEmitter>> emittersByUser = new ConcurrentHashMap<>();

    public SseEmitter register(UUID userId) {
        return register(userId, DEFAULT_TIMEOUT_MS);
    }

    public SseEmitter register(UUID userId, long timeoutMs) {
        SseEmitter emitter = new SseEmitter(timeoutMs);
        List<SseEmitter> evicted = new ArrayList<>();
        emittersByUser.compute(userId, (key, existing) -> {
            CopyOnWriteArrayList<SseEmitter> list = existing != null ? existing : new CopyOnWriteArrayList<>();
            list.add(emitter);
            while (list.size() > MAX_CONNECTIONS_PER_USER) {
                evicted.add(list.remove(0));
            }
            return list;
        });
        for (SseEmitter old : evicted) {
            completeQuietly(old);
        }

        Runnable cleanup = () -> remove(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(() -> {
            cleanup.run();
            completeQuietly(emitter);
        });
        emitter.onError(ignored -> cleanup.run());
        return emitter;
    }

    /** Gửi một sự kiện tới toàn bộ kết nối đang mở của người dùng; tự gỡ kết nối hỏng. */
    public void sendToUser(UUID userId, String eventName, String eventId, Object data) {
        CopyOnWriteArrayList<SseEmitter> emitters = emittersByUser.get(userId);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            SseEmitter.SseEventBuilder builder = SseEmitter.event()
                    .name(eventName)
                    .data(data);
            if (eventId != null && !eventId.isBlank()) {
                builder.id(eventId);
            }
            sendEvent(userId, emitter, builder);
        }
    }

    /** Gửi một sự kiện tới một kết nối cụ thể (dùng khi gửi bù hoặc khởi tạo luồng). */
    public boolean sendToEmitter(UUID userId, SseEmitter emitter, String eventName, String eventId, Object data) {
        SseEmitter.SseEventBuilder builder = SseEmitter.event()
                .name(eventName)
                .data(data);
        if (eventId != null && !eventId.isBlank()) {
            builder.id(eventId);
        }
        return sendEvent(userId, emitter, builder);
    }

    /** Gửi bình luận giữ kết nối tới toàn bộ kết nối đang mở (mỗi 25 giây). */
    public void sendHeartbeat() {
        for (Map.Entry<UUID, CopyOnWriteArrayList<SseEmitter>> entry : emittersByUser.entrySet()) {
            UUID userId = entry.getKey();
            for (SseEmitter emitter : entry.getValue()) {
                sendEvent(userId, emitter, SseEmitter.event().comment("heartbeat"));
            }
        }
    }

    /** Đóng ngay toàn bộ luồng SSE của một người dùng (ví dụ khi tài khoản bị khóa – NFR-23). */
    public void disconnectUser(UUID userId) {
        CopyOnWriteArrayList<SseEmitter> removed = emittersByUser.remove(userId);
        if (removed == null) {
            return;
        }
        for (SseEmitter emitter : removed) {
            completeQuietly(emitter);
        }
    }

    public int activeConnectionCount() {
        return emittersByUser.values().stream().mapToInt(List::size).sum();
    }

    public int activeConnectionCount(UUID userId) {
        List<SseEmitter> emitters = emittersByUser.get(userId);
        return emitters == null ? 0 : emitters.size();
    }

    public void remove(UUID userId, SseEmitter emitter) {
        emittersByUser.computeIfPresent(userId, (key, list) -> {
            list.remove(emitter);
            return list.isEmpty() ? null : list;
        });
    }

    private boolean sendEvent(UUID userId, SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
            return true;
        } catch (IOException | IllegalStateException ex) {
            remove(userId, emitter);
            completeQuietly(emitter);
            return false;
        }
    }

    private void completeQuietly(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (Exception ignored) {
            // Kết nối đã đóng từ phía trình duyệt hoặc container.
        }
    }
}

package com.giapha.modules.community.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Kiểm thử đơn vị bộ đăng ký kết nối SSE: 100 kết nối đồng thời, dọn dẹp không rò rỉ bộ nhớ (NFR-11, NFR-23). */
class SseEmitterRegistryTest {

    @Test
    void hundredConcurrentConnections_registerAndCleanUpWithoutLeak() {
        SseEmitterRegistry registry = new SseEmitterRegistry();
        List<UUID> users = new ArrayList<>();

        for (int i = 0; i < 100; i++) {
            UUID userId = UUID.randomUUID();
            users.add(userId);
            registry.register(userId, 60_000L);
        }

        assertThat(registry.activeConnectionCount()).isEqualTo(100);

        // Ngắt toàn bộ kết nối -> không còn bản ghi thừa trong bộ nhớ.
        for (UUID userId : users) {
            registry.disconnectUser(userId);
        }
        assertThat(registry.activeConnectionCount()).isZero();
    }

    @Test
    void disconnectUser_removesOnlyTargetUserEmitters() {
        SseEmitterRegistry registry = new SseEmitterRegistry();
        UUID userA = UUID.randomUUID();
        UUID userB = UUID.randomUUID();

        registry.register(userA, 60_000L);
        registry.register(userA, 60_000L);
        SseEmitter emitterB = registry.register(userB, 60_000L);

        assertThat(registry.activeConnectionCount(userA)).isEqualTo(2);
        assertThat(registry.activeConnectionCount(userB)).isEqualTo(1);

        registry.disconnectUser(userA);

        assertThat(registry.activeConnectionCount(userA)).isZero();
        assertThat(registry.activeConnectionCount(userB)).isEqualTo(1);

        registry.remove(userB, emitterB);
        assertThat(registry.activeConnectionCount()).isZero();
    }

    @Test
    void register_capsConnectionsPerUser() {
        SseEmitterRegistry registry = new SseEmitterRegistry();
        UUID userId = UUID.randomUUID();

        for (int i = 0; i < SseEmitterRegistry.MAX_CONNECTIONS_PER_USER + 5; i++) {
            registry.register(userId, 60_000L);
        }

        assertThat(registry.activeConnectionCount(userId)).isEqualTo(SseEmitterRegistry.MAX_CONNECTIONS_PER_USER);
        registry.disconnectUser(userId);
        assertThat(registry.activeConnectionCount()).isZero();
    }
}

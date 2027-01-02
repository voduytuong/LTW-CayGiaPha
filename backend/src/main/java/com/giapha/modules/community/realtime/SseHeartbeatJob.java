package com.giapha.modules.community.realtime;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Gửi dòng giữ kết nối ({@code : heartbeat}) mỗi 25 giây để tránh Nginx hoặc proxy ngắt luồng SSE nhàn rỗi (SRS 5.6).
 */
@Component
public class SseHeartbeatJob {

    public static final long HEARTBEAT_INTERVAL_SECONDS = 25L;

    private static final Logger log = LoggerFactory.getLogger(SseHeartbeatJob.class);

    private final SseEmitterRegistry registry;
    private ScheduledExecutorService scheduler;

    public SseHeartbeatJob(SseEmitterRegistry registry) {
        this.registry = registry;
    }

    @PostConstruct
    void start() {
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "sse-heartbeat");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleAtFixedRate(
                this::runHeartbeat,
                HEARTBEAT_INTERVAL_SECONDS,
                HEARTBEAT_INTERVAL_SECONDS,
                TimeUnit.SECONDS);
    }

    @PreDestroy
    void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

    void runHeartbeat() {
        try {
            registry.sendHeartbeat();
        } catch (RuntimeException ex) {
            log.warn("Lỗi gửi heartbeat SSE: {}", ex.getMessage());
        }
    }
}

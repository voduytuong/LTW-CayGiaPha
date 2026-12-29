package com.giapha.common.security;

import com.giapha.common.exception.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Giới hạn số lần gọi theo khóa, ví dụ địa chỉ IP: không quá {@code limit} lần trong bất kỳ khoảng {@code window}
 * nào. Đếm trong bộ nhớ nên chỉ đúng khi chạy một máy chủ, và đếm lại từ đầu khi khởi động lại.
 */
public class RateLimiter {

    private final int limit;
    private final Duration window;
    private final Clock clock;
    /** Thời điểm các lượt được nhận còn trong khoảng đang tính, cũ trước mới sau. Danh sách không bị sửa tại chỗ. */
    private final ConcurrentHashMap<String, List<Instant>> windows = new ConcurrentHashMap<>();
    private volatile Instant nextCleanup = Instant.EPOCH;

    public RateLimiter(int limit, Duration window, Clock clock) {
        this.limit = limit;
        this.window = window;
        this.clock = clock;
    }

    /** Nhận một lượt gọi. Vượt giới hạn thì ném RATE_001 kèm số giây phải chờ; lượt bị chặn không được tính. */
    public void acquire(String key) {
        Instant now = clock.instant();
        forgetExpiredKeys(now);
        windows.compute(key, (ignored, accepted) -> {
            List<Instant> recent = new ArrayList<>();
            if (accepted != null) {
                accepted.stream().filter(at -> isRecent(at, now)).forEach(recent::add);
            }
            if (recent.size() >= limit) {
                long wait = Duration.between(now, recent.get(0).plus(window)).toSeconds();
                throw ApiException.rateLimited((int) Math.max(1, wait));
            }
            recent.add(now);
            return List.copyOf(recent);
        });
    }

    int trackedKeys() {
        return windows.size();
    }

    /** Mỗi khoảng dọn một lần, để địa chỉ chỉ gọi vài lần không nằm mãi trong bộ nhớ. */
    private void forgetExpiredKeys(Instant now) {
        if (now.isBefore(nextCleanup)) {
            return;
        }
        nextCleanup = now.plus(window);
        windows.values().removeIf(accepted -> !isRecent(accepted.get(accepted.size() - 1), now));
    }

    private boolean isRecent(Instant at, Instant now) {
        return now.isBefore(at.plus(window));
    }
}

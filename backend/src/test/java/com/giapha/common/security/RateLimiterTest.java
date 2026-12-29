package com.giapha.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private final MovableClock clock = new MovableClock();
    private final RateLimiter limiter = new RateLimiter(3, Duration.ofMinutes(1), clock);

    @Test
    void requestOverTheLimitIsToldHowLongToWait() {
        limiter.acquire("a");
        clock.advance(20);
        limiter.acquire("a");
        limiter.acquire("a");

        // Lượt đầu tiên hết hạn sau 60 giây, đã qua 20 giây.
        assertLimited("a", 40);
    }

    @Test
    void eachKeyIsCountedSeparately() {
        IntStream.range(0, 3).forEach(i -> limiter.acquire("a"));

        assertAllowed("b");
    }

    /** Không đếm theo phút cố định: dồn 3 lượt cuối phút này và 3 lượt đầu phút sau vẫn bị chặn. */
    @Test
    void limitHoldsForAnySixtySeconds() {
        limiter.acquire("a");
        clock.advance(59);
        limiter.acquire("a");
        limiter.acquire("a");
        clock.advance(1);

        assertAllowed("a");
        assertLimited("a", 59);
    }

    /** Người bị chặn thử lại liên tục vẫn được phục vụ đúng thời điểm đã báo. */
    @Test
    void rejectedRequestsDoNotExtendTheWait() {
        IntStream.range(0, 3).forEach(i -> limiter.acquire("a"));
        clock.advance(30);
        assertLimited("a", 30);
        assertLimited("a", 30);
        clock.advance(30);

        assertAllowed("a");
    }

    @Test
    void parallelRequestsCannotExceedTheLimit() {
        AtomicInteger allowed = new AtomicInteger();

        IntStream.range(0, 200).parallel().forEach(i -> {
            try {
                limiter.acquire("a");
                allowed.incrementAndGet();
            } catch (ApiException ex) {
                assertThat(ex.getCode()).isEqualTo(ErrorCode.RATE_001);
            }
        });

        assertThat(allowed).hasValue(3);
    }

    /** Mỗi địa chỉ lạ chiếm một chỗ trong bộ nhớ; chỗ đã hết hạn phải được dọn. */
    @Test
    void forgetsKeysThatStoppedCalling() {
        IntStream.range(0, 500).forEach(i -> limiter.acquire("ip-" + i));
        clock.advance(61);
        limiter.acquire("a");

        assertThat(limiter.trackedKeys()).isEqualTo(1);
    }

    private void assertAllowed(String key) {
        assertThatCode(() -> limiter.acquire(key)).doesNotThrowAnyException();
    }

    private void assertLimited(String key, int retryAfterSeconds) {
        assertThatThrownBy(() -> limiter.acquire(key)).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getCode()).isEqualTo(ErrorCode.RATE_001);
            assertThat(ex.getRetryAfterSeconds()).isEqualTo(retryAfterSeconds);
        });
    }

    private static final class MovableClock extends Clock {

        private Instant now = Instant.parse("2026-12-30T03:00:00Z");

        void advance(int seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}

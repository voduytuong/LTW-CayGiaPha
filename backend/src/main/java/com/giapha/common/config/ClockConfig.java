package com.giapha.common.config;

import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Đồng hồ chung. Lớp nào cần "bây giờ" thì nhận Clock qua hàm dựng để kiểm thử đặt được thời điểm. */
@Configuration
public class ClockConfig {

    /** Giờ UTC, tròn giây như kiểu DATETIME của MySQL, nên giá trị trả về trùng với giá trị đã lưu. */
    @Bean
    public Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofSeconds(1));
    }
}

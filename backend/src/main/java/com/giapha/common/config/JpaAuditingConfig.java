package com.giapha.common.config;

import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** Tự điền created_at, updated_at, created_by, updated_by của BaseEntity. */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware", dateTimeProviderRef = "auditingClock")
public class JpaAuditingConfig {

    /** Rỗng khi chưa đăng nhập (đăng ký, việc chạy định kỳ): created_by, updated_by để NULL. */
    @Bean
    public AuditorAware<UUID> auditorAware() {
        return () -> CurrentUser.find().map(AuthenticatedUser::userId);
    }

    @Bean
    public DateTimeProvider auditingClock(Clock clock) {
        return () -> Optional.of(clock.instant());
    }
}

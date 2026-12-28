package com.giapha.modules.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.dto.ConfigUpdateRequest;
import com.giapha.modules.auth.entity.SystemConfig;
import com.giapha.modules.auth.repository.SystemConfigRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConfigServiceTest {

    private final SystemConfigRepository repository = mock(SystemConfigRepository.class);
    private final MovableClock clock = new MovableClock();
    private final ConfigService service =
            new ConfigService(repository, mock(PermissionGuard.class), mock(AuditLogger.class), clock);

    @BeforeEach
    void setUp() {
        store("5");
    }

    @Test
    void newValueTakesEffectWithinOneMinute() {
        assertThat(service.getInt("upload.max_image_mb")).isEqualTo(5);

        // Máy chủ khác, hoặc người vận hành, đổi thẳng trong cơ sở dữ liệu.
        store("4");
        clock.advance(Duration.ofSeconds(61));

        assertThat(service.getInt("upload.max_image_mb")).isEqualTo(4);
    }

    @Test
    void unknownKeyIsProgrammingErrorNotSilentNull() {
        assertThatThrownBy(() -> service.getString("khong.co")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("khong.co");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "app.name                  | ' '            | Phải có từ 1 đến 100 ký tự",
            "upload.max_image_mb       | 0              | Phải là số nguyên từ 1 đến 5",
            "upload.max_image_mb       | 2.5            | Phải là số nguyên từ 1 đến 5",
            "upload.allowed_image_types| jpg,gif        | 'Chỉ gồm jpg, png, webp, cách nhau bằng dấu phẩy'",
            "membership.approval_mode  | AUTO           | Chỉ nhận MANUAL hoặc FAMILY_HEAD_ONLY",
            "auth.access_token_minutes | 0              | Phải là số nguyên từ 1 đến 60",
            "auth.refresh_token_days   | 31             | Phải là số nguyên từ 1 đến 30"
    })
    void rejectsValueOutsideAllowedRange(String key, String value, String message) {
        when(repository.findAllActive()).thenReturn(List.of(new SystemConfig(key, "cũ", "STRING", "mô tả")));

        assertThatThrownBy(() -> service.update(request(key, value)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getDetails()).isEqualTo(Map.of(key, message)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "upload.max_image_mb       | 1",
            "upload.allowed_image_types| webp,png",
            "membership.approval_mode  | FAMILY_HEAD_ONLY",
            "auth.access_token_minutes | 60",
            "auth.refresh_token_days   | 1"
    })
    void acceptsValueInsideAllowedRange(String key, String value) {
        when(repository.findAllActive()).thenReturn(List.of(new SystemConfig(key, "cũ", "STRING", "mô tả")));

        assertThatCode(() -> service.update(request(key, value))).doesNotThrowAnyException();
    }

    private void store(String maxImageMb) {
        when(repository.findAllActive()).thenReturn(
                List.of(new SystemConfig("upload.max_image_mb", maxImageMb, "INTEGER", "Dung lượng ảnh")));
    }

    private static ConfigUpdateRequest request(String key, String value) {
        return new ConfigUpdateRequest(List.of(new ConfigUpdateRequest.Item(key, value)));
    }

    private static final class MovableClock extends Clock {

        private Instant now = Instant.parse("2026-12-28T03:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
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

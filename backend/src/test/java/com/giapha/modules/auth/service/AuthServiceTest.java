package com.giapha.modules.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.auth.dto.LoginRequest;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRoleRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Luồng đăng nhập đầy đủ nằm ở AuthApiIntegrationTest; ở đây chỉ kiểm phần không thấy được qua API. */
class AuthServiceTest {

    private static final LoginRequest LOGIN = new LoginRequest("khong.co@example.com", "MatKhau@2026");
    private static final String IP = "203.0.113.60";

    @Test
    void unknownEmailStillPaysForOneBcryptComparison() {
        // Bỏ bước này thì email không tồn tại trả lời nhanh hơn hẳn, lộ email nào đã đăng ký.
        UserRepository users = mock(UserRepository.class);
        when(users.findActiveByEmail(anyString())).thenReturn(Optional.empty());
        PasswordEncoder encoder = spy(new BCryptPasswordEncoder());
        AuthService service = new AuthService(users, mock(UserRoleRepository.class), mock(TokenService.class),
                encoder, mock(AuditLogger.class), Clock.systemUTC());

        assertThatThrownBy(() -> service.login(LOGIN, IP)).isInstanceOf(ApiException.class);

        verify(encoder, times(1)).matches(eq("MatKhau@2026"), anyString());
    }

    /** FR-06: chờ đúng số giây đã báo thì đăng nhập lại được. Lượt bị chặn không tốn một lần so BCrypt nào. */
    @Test
    void blockedLoginWorksAgainAfterTheAnnouncedWait() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2027-01-03T03:00:00Z"));
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenAnswer(call -> now.get());
        UserRepository users = mock(UserRepository.class);
        when(users.findActiveByEmail(anyString())).thenReturn(Optional.empty());
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        AuthService service = new AuthService(users, mock(UserRoleRepository.class), mock(TokenService.class),
                encoder, mock(AuditLogger.class), clock);
        for (int i = 0; i < 5; i++) {
            assertFails(service, ErrorCode.AUTH_001);
        }

        ApiException blocked = assertFails(service, ErrorCode.RATE_001);

        assertThat(blocked.getRetryAfterSeconds()).isEqualTo(60);
        verify(encoder, times(5)).matches(anyString(), any());
        now.updateAndGet(at -> at.plusSeconds(60));
        assertFails(service, ErrorCode.AUTH_001);
    }

    private static ApiException assertFails(AuthService service, ErrorCode code) {
        ApiException error = catchThrowableOfType(() -> service.login(LOGIN, IP), ApiException.class);
        assertThat(error.getCode()).isEqualTo(code);
        return error;
    }
}

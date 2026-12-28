package com.giapha.modules.auth.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.modules.auth.dto.LoginRequest;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRoleRepository;
import java.time.Clock;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Luồng đăng nhập đầy đủ nằm ở AuthApiIntegrationTest; ở đây chỉ kiểm phần không thấy được qua API. */
class AuthServiceTest {

    @Test
    void unknownEmailStillPaysForOneBcryptComparison() {
        // Bỏ bước này thì email không tồn tại trả lời nhanh hơn hẳn, lộ email nào đã đăng ký.
        UserRepository users = mock(UserRepository.class);
        when(users.findActiveByEmail(anyString())).thenReturn(Optional.empty());
        PasswordEncoder encoder = spy(new BCryptPasswordEncoder());
        AuthService service = new AuthService(users, mock(UserRoleRepository.class), mock(TokenService.class),
                encoder, mock(AuditLogger.class), Clock.systemUTC());

        assertThatThrownBy(() -> service.login(new LoginRequest("khong.co@example.com", "MatKhau@2026")))
                .isInstanceOf(ApiException.class);

        verify(encoder, times(1)).matches(eq("MatKhau@2026"), anyString());
    }
}

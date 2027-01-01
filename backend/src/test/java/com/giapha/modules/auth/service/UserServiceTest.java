package com.giapha.modules.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.modules.auth.dto.ChangePasswordRequest;
import com.giapha.modules.auth.dto.UpdateProfileRequest;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.repository.RoleRepository;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRepository.NameView;
import com.giapha.modules.auth.repository.UserRoleRepository;
import com.giapha.support.TestLogin;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Luồng đầy đủ nằm ở UserProfileApiIntegrationTest và UserCommandIntegrationTest. */
class UserServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final TokenService tokens = mock(TokenService.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final AuditLogger audit = mock(AuditLogger.class);
    private final UserService service = new UserService(users, mock(RoleRepository.class),
            mock(UserRoleRepository.class), mock(MyMembershipService.class), tokens, encoder, audit,
            Clock.systemUTC());
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void logIn() {
        SecurityContextHolder.getContext().setAuthentication(TestLogin.authentication(userId, "MEMBER"));
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    /** Thu hồi phiên trước rồi mới khóa thì phiên được làm mới ở giữa hai bước sẽ sống sót. */
    @Test
    void accountIsLockedBeforeItsSessionsAreEnded() {
        when(users.lockIfActive(eq(userId), eq("Đã mất"), any(), any())).thenReturn(1);

        assertThat(service.lock(userId, "Đã mất")).isTrue();

        InOrder order = inOrder(users, tokens);
        order.verify(users).lockIfActive(eq(userId), eq("Đã mất"), any(), any());
        order.verify(tokens).revokeAll(userId);
    }

    @Test
    void lockingALockedAccountTouchesNothing() {
        when(users.findNamesByIds(any())).thenReturn(List.of(mock(NameView.class)));

        assertThat(service.lock(userId, "Đã mất")).isFalse();

        verifyNoInteractions(tokens, audit);
    }

    /** Nhật ký giữ mãi, không sửa được, nên không được chứa thông tin cá nhân. */
    @Test
    void auditLogNamesChangedFieldsWithoutTheirValues() {
        when(users.updateProfileIfActive(any(), any(), any(), any(), any(), any())).thenReturn(1);
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setPhone("0900000009");
        request.setDateOfBirth(LocalDate.of(1990, 1, 2));

        service.updateProfile(request);

        ArgumentCaptor<Map<String, Object>> detail = ArgumentCaptor.captor();
        verify(audit).log(eq(AuditAction.USER_UPDATED), eq("USER"), eq(userId), isNull(), detail.capture());
        assertThat(detail.getValue()).isEqualTo(Map.of("fields", List.of("phone", "dateOfBirth")));
    }

    /** BCrypt chỉ xét 72 byte đầu, nên mật khẩu đúng có thêm đuôi vẫn khớp nếu không tự chặn. */
    @Test
    void overlongCurrentPasswordIsRejectedWithoutAskingBcrypt() {
        when(users.findActiveByIdForUpdate(userId))
                .thenReturn(Optional.of(new User("an@example.com", "bam", "An", null, LocalDate.of(1995, 8, 20))));
        when(encoder.matches(anyString(), anyString())).thenReturn(true);

        assertThatThrownBy(() -> service.changePassword(new ChangePasswordRequest("a".repeat(73), "MoiHon#2027")))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getDetails()).containsKey("currentPassword"));

        verify(encoder, never()).matches(anyString(), anyString());
        verifyNoInteractions(tokens);
    }
}

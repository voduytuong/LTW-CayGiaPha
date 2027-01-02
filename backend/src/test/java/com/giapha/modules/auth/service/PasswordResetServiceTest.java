package com.giapha.modules.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.dto.PasswordResetRequest;
import com.giapha.modules.auth.entity.PasswordResetCode;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.repository.PasswordResetCodeRepository;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRepository.ContactView;
import com.giapha.modules.auth.repository.UserRoleRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** Luồng đầy đủ nằm ở PasswordResetApiIntegrationTest; ở đây kiểm mốc thời gian và phần không thấy được qua API. */
class PasswordResetServiceTest {

    private static final Instant ISSUED_AT = Instant.parse("2027-01-04T03:00:00Z");
    private static final String EMAIL = "an@example.com";

    private final AtomicReference<Instant> now = new AtomicReference<>(ISSUED_AT);
    private final PasswordResetCodeRepository codes = mock(PasswordResetCodeRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final TokenService tokens = mock(TokenService.class);
    private final PasswordEncoder encoder = spy(new BCryptPasswordEncoder(4));
    private final User user = new User(EMAIL, "$2a$04$bam", "Nguyễn Văn An", null, LocalDate.of(1995, 8, 20));
    private final UUID userId = UUID.randomUUID();
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(user, "id", userId);
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenAnswer(call -> now.get());
        ContactView contact = mock(ContactView.class);
        when(contact.getId()).thenReturn(userId);
        when(contact.getEmail()).thenReturn(EMAIL);
        when(users.findContactByEmail(EMAIL)).thenReturn(Optional.of(contact));
        when(users.findActiveByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(codes.save(any())).thenAnswer(call -> {
            PasswordResetCode saved = call.getArgument(0);
            when(codes.findUnusedForUpdate(userId)).thenReturn(List.of(saved));
            return saved;
        });
        service = new PasswordResetService(codes, users, mock(UserRoleRepository.class), mock(MembershipQuery.class),
                mock(PermissionGuard.class), tokens, encoder, mock(AuditLogger.class), clock);
    }

    @Test
    void codeWorksUntilTheLastSecondOfThirtyMinutes() {
        String code = service.issueCode(userId).code();
        now.set(ISSUED_AT.plusSeconds(30 * 60 - 1));

        reset(code);

        verify(tokens).revokeAll(userId);
    }

    @Test
    void codeStopsWorkingExactlyAtTheAnnouncedTime() {
        var issued = service.issueCode(userId);
        now.set(issued.expiresAt());

        assertThat(issued.expiresAt()).isEqualTo(ISSUED_AT.plusSeconds(30 * 60));
        assertThatThrownBy(() -> reset(issued.code())).isInstanceOf(ApiException.class);
        verify(tokens, never()).revokeAll(any());
    }

    /** Bỏ bước này thì email không có tài khoản trả lời nhanh hơn hẳn, lộ email nào đã đăng ký. */
    @Test
    void unknownEmailStillPaysForOneBcryptComparison() {
        PasswordResetRequest request = new PasswordResetRequest("khong.co@example.com", "AAAAAAAA", "MoiHon#2027");

        assertThatThrownBy(() -> service.reset(request, "203.0.113.70")).isInstanceOf(ApiException.class);

        verify(encoder, times(1)).matches(eq("AAAAAAAA"), anyString());
    }

    @Test
    void codesAreUnpredictable() {
        Set<String> issued = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            issued.add(service.issueCode(userId).code());
        }

        assertThat(issued).hasSize(200);
    }

    private void reset(String code) {
        service.reset(new PasswordResetRequest(EMAIL, code, "MoiHon#2027"), "203.0.113.71");
    }
}

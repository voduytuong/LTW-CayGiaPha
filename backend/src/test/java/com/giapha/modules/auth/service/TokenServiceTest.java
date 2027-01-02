package com.giapha.modules.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.JwtProperties;
import com.giapha.common.security.JwtService;
import com.giapha.modules.auth.api.ConfigQuery;
import com.giapha.modules.auth.dto.TokenResponse;
import com.giapha.modules.auth.entity.RefreshToken;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.repository.RefreshTokenRepository;
import com.giapha.modules.auth.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class TokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-29T03:00:00Z");

    private final RefreshTokenRepository repository = mock(RefreshTokenRepository.class);
    private final ConfigQuery config = mock(ConfigQuery.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final JwtService jwtService = new JwtService(new JwtProperties("khoa-chi-dung-trong-kiem-thu".repeat(2)), clock);
    private final TokenService service = new TokenService(repository, mock(UserRepository.class), jwtService,
            config, clock);
    private final AtomicReference<RefreshToken> saved = new AtomicReference<>();
    private final User user = new User("an@example.com", "$2a$10$bam", "Nguyễn Văn An", null, LocalDate.of(1995, 8, 20));

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        when(config.getInt("auth.access_token_minutes")).thenReturn(15);
        when(config.getInt("auth.refresh_token_days")).thenReturn(7);
        when(repository.save(any())).thenAnswer(call -> {
            RefreshToken token = call.getArgument(0);
            ReflectionTestUtils.setField(token, "id", UUID.randomUUID());
            saved.set(token);
            return token;
        });
    }

    @Test
    void storesOnlySha256OfRefreshToken() throws Exception {
        String refreshToken = service.issue(user, Set.of(RoleName.MEMBER)).refreshToken();

        String sha256 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(refreshToken.getBytes(StandardCharsets.UTF_8)));
        assertThat(saved.get().getTokenHash()).isEqualTo(sha256);
        assertThat(saved.get().toString()).doesNotContain(sha256, refreshToken);
    }

    @Test
    void accessTokenPointsToTheStoredSession() {
        TokenResponse tokens = service.issue(user, Set.of(RoleName.MEMBER));

        assertThat(jwtService.parse(tokens.accessToken()))
                .isEqualTo(new AuthenticatedUser(user.getId(), saved.get().getId(), Set.of("MEMBER")));
        assertThat(tokens.user().roles()).isEqualTo(List.of(RoleName.MEMBER));
    }

    @Test
    void refreshTokenLivesAsLongAsConfigured() {
        when(config.getInt("auth.refresh_token_days")).thenReturn(3);

        service.issue(user, Set.of(RoleName.MEMBER));

        assertThat(saved.get().isUsable(Instant.parse("2027-01-01T02:59:59Z"))).isTrue();
        assertThat(saved.get().isUsable(Instant.parse("2027-01-01T03:00:00Z"))).isFalse();
    }

    @Test
    void everyLoginGetsItsOwnUnguessableToken() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            tokens.add(service.issue(user, Set.of(RoleName.MEMBER)).refreshToken());
        }

        assertThat(tokens).hasSize(100).allSatisfy(token -> assertThat(token).hasSizeGreaterThanOrEqualTo(43));
    }
}

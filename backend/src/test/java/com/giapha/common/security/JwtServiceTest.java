package com.giapha.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "khoa-chi-dung-trong-kiem-thu-".repeat(3);
    private static final Instant NOW = Instant.parse("2026-12-29T03:00:00Z");

    private final UUID userId = UUID.randomUUID();
    private final UUID sessionId = UUID.randomUUID();
    private final JwtService service = serviceAt(NOW, SECRET);

    @Test
    void tokenCarriesUserSessionAndRoles() {
        String token = service.createAccessToken(userId, sessionId, Set.of("MEMBER", "SYSTEM_ADMIN"), 15);

        assertThat(service.parse(token))
                .isEqualTo(new AuthenticatedUser(userId, sessionId, Set.of("MEMBER", "SYSTEM_ADMIN")));
    }

    @Test
    void tokenIsSignedWithHs256() {
        String header = service.createAccessToken(userId, sessionId, Set.of("MEMBER"), 15).split("\\.")[0];

        assertThat(new String(Base64.getUrlDecoder().decode(header), StandardCharsets.UTF_8))
                .contains("\"alg\":\"HS256\"");
    }

    @Test
    void tokenStopsWorkingAfterItsLifetime() {
        String token = service.createAccessToken(userId, sessionId, Set.of("MEMBER"), 15);

        assertThat(serviceAt(NOW.plus(Duration.ofMinutes(14)), SECRET).parse(token).userId()).isEqualTo(userId);
        assertInvalid(serviceAt(NOW.plus(Duration.ofMinutes(16)), SECRET), token);
    }

    @Test
    void rejectsTamperedForeignAndMalformedTokens() {
        String token = service.createAccessToken(userId, sessionId, Set.of("MEMBER"), 15);
        String[] parts = token.split("\\.");
        String adminPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                        .replace("MEMBER", "SYSTEM_ADMIN").getBytes(StandardCharsets.UTF_8));

        assertInvalid(service, parts[0] + "." + adminPayload + "." + parts[2]);
        assertInvalid(serviceAt(NOW, "khoa-khac-".repeat(5)), token);
        assertInvalid(service, "khong.phai.token");
        assertInvalid(service, "");
    }

    @Test
    void rejectsTokenIssuedForAnotherPurpose() {
        // Vé mở luồng thông báo (SSE) cũng ký bằng khóa này, nhưng không được dùng thay access token.
        String sseTicket = Jwts.builder().subject(userId.toString()).claim("typ", "sse")
                .claim("sid", sessionId.toString()).claim("roles", List.of("MEMBER"))
                .expiration(Date.from(NOW.plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256).compact();

        assertInvalid(service, sseTicket);
    }

    @Test
    void refusesToStartWithShortSecretWithoutPrintingIt() {
        assertThatThrownBy(() -> serviceAt(NOW, "ngan-qua")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET").hasMessageNotContaining("ngan-qua");
    }

    private static void assertInvalid(JwtService service, String token) {
        assertThatThrownBy(() -> service.parse(token)).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.AUTH_002));
    }

    private static JwtService serviceAt(Instant now, String secret) {
        return new JwtService(new JwtProperties(secret), Clock.fixed(now, ZoneOffset.UTC));
    }
}

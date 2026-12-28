package com.giapha.common.security;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

/** Tạo và kiểm tra access token (JWT, HS256). */
@Component
public class JwtService {

    private static final int MIN_SECRET_BYTES = 32;
    private static final String SESSION_ID = "sid";
    private static final String ROLES = "roles";
    /** Phân biệt access token với loại token khác ký cùng khóa, ví dụ vé mở luồng thông báo. */
    private static final String TYPE = "typ";
    private static final String ACCESS = "access";

    private final SecretKey key;
    private final JwtParser parser;
    private final Clock clock;

    public JwtService(JwtProperties properties, Clock clock) {
        byte[] secret = properties.secret() == null
                ? new byte[0] : properties.secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET phải dài ít nhất " + MIN_SECRET_BYTES + " byte");
        }
        this.key = Keys.hmacShaKeyFor(secret);
        this.clock = clock;
        this.parser = Jwts.parser().verifyWith(key).require(TYPE, ACCESS)
                .clock(() -> Date.from(clock.instant())).build();
    }

    public String createAccessToken(UUID userId, UUID sessionId, Set<String> roles, int minutes) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(userId.toString())
                .claim(TYPE, ACCESS)
                .claim(SESSION_ID, sessionId.toString())
                .claim(ROLES, List.copyOf(roles))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(minutes))))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** Ném AUTH_002 khi token sai chữ ký, hết hạn, sai loại hoặc không đọc được. */
    public AuthenticatedUser parse(String token) {
        try {
            Claims claims = parser.parseSignedClaims(token).getPayload();
            Set<String> roles = ((List<?>) claims.get(ROLES, List.class)).stream()
                    .map(String::valueOf).collect(Collectors.toUnmodifiableSet());
            return new AuthenticatedUser(UUID.fromString(claims.getSubject()),
                    UUID.fromString(claims.get(SESSION_ID, String.class)), roles);
        } catch (JwtException | IllegalArgumentException | NullPointerException ex) {
            throw new ApiException(ErrorCode.AUTH_002);
        }
    }
}

package com.giapha.modules.community.realtime;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.JwtProperties;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.auth.entity.UserStatus;
import com.giapha.modules.community.dto.StreamTicketResponse;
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
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/**
 * Cấp và xác thực vé kết nối luồng thông báo tức thời (SSE) bằng JWT HS256 hạn 60 giây (FR-73, NFR-23).
 * Dùng loại {@code typ = "sse"} để tách biệt hoàn toàn với access token ({@code typ = "access"}).
 */
@Service
public class StreamTicketService {

    public static final int TICKET_TTL_SECONDS = 60;
    private static final int MIN_SECRET_BYTES = 32;
    private static final String TYPE = "typ";
    private static final String SSE_TYPE = "sse";

    private final SecretKey key;
    private final JwtParser parser;
    private final Clock clock;
    private final UserQuery userQuery;

    public StreamTicketService(JwtProperties properties, Clock clock, UserQuery userQuery) {
        byte[] secret = properties.secret() == null
                ? new byte[0]
                : properties.secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET phải dài ít nhất " + MIN_SECRET_BYTES + " byte");
        }
        this.key = Keys.hmacShaKeyFor(secret);
        this.clock = clock;
        this.userQuery = userQuery;
        this.parser = Jwts.parser()
                .verifyWith(key)
                .require(TYPE, SSE_TYPE)
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    /** Cấp vé SSE hạn 60 giây gắn với một người dùng đang hoạt động. */
    public StreamTicketResponse issueTicket(UUID userId) {
        Instant now = clock.instant();
        String token = Jwts.builder()
                .subject(userId.toString())
                .claim(TYPE, SSE_TYPE)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofSeconds(TICKET_TTL_SECONDS))))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        return new StreamTicketResponse(token, TICKET_TTL_SECONDS);
    }

    /**
     * Xác thực vé SSE và kiểm tra tài khoản còn hoạt động.
     * Trả 401 AUTH_002 nếu thiếu/sai/hết hạn/sai loại vé; trả 403 AUTH_003 nếu tài khoản bị khóa.
     */
    public UUID validateTicket(String ticket) {
        if (ticket == null || ticket.isBlank()) {
            throw new ApiException(ErrorCode.AUTH_002);
        }
        UUID userId;
        try {
            Claims claims = parser.parseSignedClaims(ticket).getPayload();
            userId = UUID.fromString(claims.getSubject());
        } catch (JwtException | IllegalArgumentException | NullPointerException ex) {
            throw new ApiException(ErrorCode.AUTH_002);
        }

        UserStatus status = resolveUserStatus(userId);
        if (status != UserStatus.ACTIVE) {
            throw new ApiException(ErrorCode.AUTH_003);
        }
        return userId;
    }

    private UserStatus resolveUserStatus(UUID userId) {
        try {
            return userQuery.getStatus(userId);
        } catch (ApiException ex) {
            throw new ApiException(ErrorCode.AUTH_002);
        }
    }
}

package com.giapha.modules.community.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.JwtProperties;
import com.giapha.common.security.JwtService;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.auth.entity.UserStatus;
import com.giapha.modules.community.dto.StreamTicketResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Kiểm thử đơn vị cấp và xác thực vé SSE ngắn hạn 60 giây (FR-73, NFR-23). */
class StreamTicketServiceTest {

    private static final String SECRET = "test-jwt-secret-key-for-sse-tickets-at-least-32-bytes";
    private static final Instant NOW = Instant.parse("2027-01-02T10:00:00Z");

    private final JwtProperties properties = new JwtProperties(SECRET);
    private final UserQuery userQuery = mock(UserQuery.class);

    @Test
    void issueAndValidate_validTicketReturnsUserId() {
        UUID userId = UUID.randomUUID();
        when(userQuery.getStatus(userId)).thenReturn(UserStatus.ACTIVE);
        StreamTicketService service = new StreamTicketService(properties, Clock.fixed(NOW, ZoneOffset.UTC), userQuery);

        StreamTicketResponse issued = service.issueTicket(userId);

        assertThat(issued.expiresIn()).isEqualTo(60);
        assertThat(issued.ticket()).isNotBlank();
        assertThat(service.validateTicket(issued.ticket())).isEqualTo(userId);
    }

    @Test
    void validate_expiredTicketThrowsAuth002() {
        UUID userId = UUID.randomUUID();
        when(userQuery.getStatus(userId)).thenReturn(UserStatus.ACTIVE);
        StreamTicketService issuer = new StreamTicketService(properties, Clock.fixed(NOW, ZoneOffset.UTC), userQuery);
        StreamTicketService laterValidator = new StreamTicketService(
                properties, Clock.fixed(NOW.plusSeconds(61), ZoneOffset.UTC), userQuery);

        String ticket = issuer.issueTicket(userId).ticket();

        assertThatThrownBy(() -> laterValidator.validateTicket(ticket))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.AUTH_002);
    }

    @Test
    void validate_accessTokenAndStreamTicketAreNotInterchangeable() {
        UUID userId = UUID.randomUUID();
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        when(userQuery.getStatus(userId)).thenReturn(UserStatus.ACTIVE);
        JwtService jwtService = new JwtService(properties, clock);
        StreamTicketService ticketService = new StreamTicketService(properties, clock, userQuery);

        String accessToken = jwtService.createAccessToken(userId, UUID.randomUUID(), Set.of("MEMBER"), 15);
        String streamTicket = ticketService.issueTicket(userId).ticket();

        assertThatThrownBy(() -> ticketService.validateTicket(accessToken))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.AUTH_002);

        assertThatThrownBy(() -> jwtService.parse(streamTicket))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.AUTH_002);
    }

    @Test
    void validate_missingOrMalformedTicketThrowsAuth002() {
        StreamTicketService service = new StreamTicketService(properties, Clock.fixed(NOW, ZoneOffset.UTC), userQuery);

        assertThatThrownBy(() -> service.validateTicket(null))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.AUTH_002);

        assertThatThrownBy(() -> service.validateTicket("not-a-jwt"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.AUTH_002);
    }

    @Test
    void validate_lockedUserThrowsAuth003() {
        UUID userId = UUID.randomUUID();
        when(userQuery.getStatus(userId)).thenReturn(UserStatus.LOCKED);
        StreamTicketService service = new StreamTicketService(properties, Clock.fixed(NOW, ZoneOffset.UTC), userQuery);

        String ticket = service.issueTicket(userId).ticket();

        assertThatThrownBy(() -> service.validateTicket(ticket))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.AUTH_003);
    }
}

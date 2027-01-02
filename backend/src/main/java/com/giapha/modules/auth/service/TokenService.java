package com.giapha.modules.auth.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.JwtService;
import com.giapha.modules.auth.api.ConfigQuery;
import com.giapha.modules.auth.dto.TokenResponse;
import com.giapha.modules.auth.dto.TokenResponse.UserSummary;
import com.giapha.modules.auth.entity.RefreshToken;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.repository.RefreshTokenRepository;
import com.giapha.modules.auth.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cấp, dùng và thu hồi token của các phiên đăng nhập. */
@Service
public class TokenService {

    private static final int REFRESH_TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final ConfigQuery configQuery;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public TokenService(RefreshTokenRepository refreshTokenRepository, UserRepository userRepository,
                        JwtService jwtService, ConfigQuery configQuery, Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.configQuery = configQuery;
        this.clock = clock;
    }

    /** Mở một phiên mới. Access token mang mã phiên để đăng xuất thu hồi đúng refresh token. */
    @Transactional
    public TokenResponse issue(User user, Set<RoleName> roles) {
        String refreshToken = newRefreshToken();
        Duration lifetime = Duration.ofDays(configQuery.getInt("auth.refresh_token_days"));
        RefreshToken session = refreshTokenRepository.save(
                new RefreshToken(user.getId(), sha256(refreshToken), clock.instant().plus(lifetime)));

        String accessToken = jwtService.createAccessToken(user.getId(), session.getId(),
                roles.stream().map(RoleName::name).collect(Collectors.toSet()),
                configQuery.getInt("auth.access_token_minutes"));
        UserSummary summary = new UserSummary(user.getId(), user.getEmail(), user.getFullName(),
                roles.stream().sorted().toList());
        return new TokenResponse(accessToken, refreshToken, summary);
    }

    /**
     * Dùng refresh token để làm mới phiên. Token chỉ dùng được một lần nên bị thu hồi ngay (FR-03).
     *
     * @return tài khoản sở hữu phiên; ném AUTH_002 khi token không tồn tại, hết hạn hoặc đã dùng
     */
    @Transactional
    public UUID consume(String refreshToken) {
        Instant now = clock.instant();
        return refreshTokenRepository.findByTokenHash(sha256(refreshToken))
                .filter(session -> session.isUsable(now))
                .filter(session -> userRepository.holdActiveById(session.getUserId()).isPresent())
                .filter(session -> refreshTokenRepository.revokeIfActive(session.getId(), now) == 1)
                .map(RefreshToken::getUserId)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_002));
    }

    /** Kết thúc một phiên; không báo lỗi khi phiên đã kết thúc từ trước. */
    @Transactional
    public void revoke(UUID sessionId) {
        refreshTokenRepository.revokeIfActive(sessionId, clock.instant());
    }

    /**
     * Kết thúc mọi phiên của tài khoản, dùng khi khóa tài khoản hoặc đổi mật khẩu. Nơi gọi phải sửa dòng tài khoản
     * trước, để phiên đang được làm mới cùng lúc cũng bị thu hồi.
     */
    @Transactional
    public void revokeAll(UUID userId) {
        refreshTokenRepository.revokeAllOfUser(userId, clock.instant());
    }

    private String newRefreshToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Máy chủ không hỗ trợ SHA-256", ex);
        }
    }
}

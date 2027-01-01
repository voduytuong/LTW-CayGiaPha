package com.giapha.modules.auth.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.RateLimiter;
import com.giapha.modules.auth.dto.LoginRequest;
import com.giapha.modules.auth.dto.NewPassword;
import com.giapha.modules.auth.dto.RefreshTokenRequest;
import com.giapha.modules.auth.dto.TokenResponse;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.entity.UserStatus;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRoleRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Đăng nhập, làm mới phiên, đăng xuất (FR-02 đến FR-04, FR-06). */
@Service
public class AuthService {

    private static final String USER = "USER";
    /** Cho mỗi cặp địa chỉ IP và email, tính cả lần đăng nhập đúng (FR-06, SRS-03). */
    private static final int LOGINS_PER_MINUTE = 5;

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogger auditLogger;
    private final Clock clock;
    private final RateLimiter loginLimiter;
    /** Băm của một chuỗi ngẫu nhiên, dùng khi email không tồn tại để thời gian trả lời như nhau. */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, UserRoleRepository userRoleRepository,
                       TokenService tokenService, PasswordEncoder passwordEncoder, AuditLogger auditLogger,
                       Clock clock) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.tokenService = tokenService;
        this.passwordEncoder = passwordEncoder;
        this.auditLogger = auditLogger;
        this.clock = clock;
        this.loginLimiter = new RateLimiter(LOGINS_PER_MINUTE, Duration.ofMinutes(1), clock);
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /** Ném ApiException không hoàn tác giao dịch, để nhật ký đăng nhập thất bại và bị chặn vẫn được lưu. */
    @Transactional(noRollbackFor = ApiException.class)
    public TokenResponse login(LoginRequest request, String ip) {
        try {
            loginLimiter.acquire(ip + ' ' + request.email());
        } catch (ApiException limited) {
            User target = findByEmail(request.email());
            auditLogger.logAs(null, null, AuditAction.LOGIN_BLOCKED, USER, target == null ? null : target.getId(),
                    Map.of("email", request.email(), "reason", "RATE_LIMITED"));
            throw limited;
        }
        User user = findByEmail(request.email());

        if (!passwordMatches(request.password(), user) || user == null) {
            throw wrongLogin(user, request.email());
        }

        Set<RoleName> roles = userRoleRepository.findRoleNamesByUserId(user.getId());
        String auditRole = RoleName.highestOf(roles).name();
        // Ghi giờ đăng nhập trước khi cấp token. Thêm refresh_token giữ khóa chia sẻ trên dòng tài khoản (khóa ngoại),
        // nên nếu cấp token trước thì hai lần đăng nhập cùng lúc chờ khóa của nhau và một lần trả 500.
        if (!user.isActive()
                || userRepository.recordLoginIfActive(user.getId(), user.getPasswordHash(), clock.instant()) == 0) {
            // Mật khẩu vừa đổi trong lúc so: phiên cấp lúc này sẽ sống sót sau lần thu hồi, nên coi như sai mật khẩu.
            if (user.isActive() && userRepository.readLatestStatus(user.getId().toString())
                    .filter(UserStatus.ACTIVE.name()::equals).isPresent()) {
                throw wrongLogin(user, request.email());
            }
            auditLogger.logAs(user.getId(), auditRole, AuditAction.LOGIN_BLOCKED, USER, user.getId(),
                    Map.of("reason", "ACCOUNT_LOCKED"));
            throw new ApiException(ErrorCode.AUTH_003);
        }

        TokenResponse tokens = tokenService.issue(user, roles);
        auditLogger.logAs(user.getId(), auditRole, AuditAction.LOGIN_SUCCESS, USER, user.getId(), null);
        return tokens;
    }

    /**
     * Đổi refresh token lấy cặp token mới, trong một giao dịch: không cấp được token mới thì token cũ vẫn còn
     * dùng được. Vai trò đọc lại từ cơ sở dữ liệu.
     */
    @Transactional
    public TokenResponse refresh(RefreshTokenRequest request) {
        UUID userId = tokenService.consume(request.refreshToken());
        User user = userRepository.findActiveById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_002));
        if (!user.isActive()) {
            throw new ApiException(ErrorCode.AUTH_003);
        }
        TokenResponse tokens = tokenService.issue(user, userRoleRepository.findRoleNamesByUserId(userId));
        return new TokenResponse(tokens.accessToken(), tokens.refreshToken(), null);
    }

    /** Thu hồi phiên của thiết bị đang dùng, các thiết bị khác vẫn đăng nhập. */
    public void logout() {
        tokenService.revoke(CurrentUser.require().sessionId());
    }

    private ApiException wrongLogin(User user, String email) {
        auditLogger.logAs(null, null, AuditAction.LOGIN_FAILED, USER, user == null ? null : user.getId(),
                Map.of("email", email));
        return new ApiException(ErrorCode.AUTH_001);
    }

    private User findByEmail(String email) {
        // MySQL so email không phân biệt dấu, nên so lại đúng từng chữ.
        return userRepository.findActiveByEmail(email).filter(found -> found.getEmail().equals(email)).orElse(null);
    }

    private boolean passwordMatches(String password, User user) {
        // Mật khẩu quá 72 byte chắc chắn sai, vì lúc đăng ký đã bị từ chối (SRS-39).
        if (NewPassword.Validator.exceedsBcryptLimit(password)) {
            return false;
        }
        return passwordEncoder.matches(password, user == null ? dummyHash : user.getPasswordHash());
    }
}

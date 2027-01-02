package com.giapha.modules.auth.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.PermissionGuard;
import com.giapha.common.security.RateLimiter;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.auth.dto.PasswordResetCodeResponse;
import com.giapha.modules.auth.dto.PasswordResetRequest;
import com.giapha.modules.auth.entity.PasswordResetCode;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.repository.PasswordResetCodeRepository;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRoleRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Đặt lại mật khẩu bằng mã do Trưởng họ hoặc Quản trị viên cấp, hệ thống không gửi email (FR-07). */
@Service
public class PasswordResetService {

    private static final String USER = "USER";
    /** Bỏ 0, O, 1, I, L vì dễ nhầm khi đọc mã cho nhau nghe. */
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final Duration LIFETIME = Duration.ofMinutes(30);
    /** Như đăng nhập, cho mỗi cặp địa chỉ IP và email (SRS-05, NFR-19). */
    private static final int RESETS_PER_MINUTE = 5;

    private final PasswordResetCodeRepository codeRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final MembershipQuery memberships;
    private final PermissionGuard permissionGuard;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogger auditLogger;
    private final Clock clock;
    private final RateLimiter rateLimiter;
    private final SecureRandom random = new SecureRandom();
    /** So với băm này khi không có mã nào, để thời gian trả lời không lộ email có tài khoản hay không. */
    private final String dummyHash;

    public PasswordResetService(PasswordResetCodeRepository codeRepository, UserRepository userRepository,
                                UserRoleRepository userRoleRepository, MembershipQuery memberships,
                                PermissionGuard permissionGuard, TokenService tokenService,
                                PasswordEncoder passwordEncoder, AuditLogger auditLogger, Clock clock) {
        this.codeRepository = codeRepository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.memberships = memberships;
        this.permissionGuard = permissionGuard;
        this.tokenService = tokenService;
        this.passwordEncoder = passwordEncoder;
        this.auditLogger = auditLogger;
        this.clock = clock;
        this.rateLimiter = new RateLimiter(RESETS_PER_MINUTE, Duration.ofMinutes(1), clock);
        this.dummyHash = passwordEncoder.encode(newCode());
    }

    /** Trưởng họ cấp cho tài khoản trong dòng họ mình, Quản trị viên cấp cho mọi tài khoản. Mã cũ bị hủy. */
    @Transactional
    public PasswordResetCodeResponse issueCode(UUID userId) {
        User user = userRepository.findActiveByIdForUpdate(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001, "Không tìm thấy tài khoản"));
        MembershipView membership = memberships.getMembership(userId);
        if (membership == null) {
            permissionGuard.requireSystemAdmin();
        } else {
            permissionGuard.requireFamilyAdmin(membership.familyId());
        }
        if (!user.isActive()) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Tài khoản đang bị khóa, cần mở khóa trước khi cấp mã");
        }

        codeRepository.findUnusedForUpdate(userId).forEach(PasswordResetCode::softDelete);
        String code = newCode();
        Instant expiresAt = clock.instant().plus(LIFETIME);
        codeRepository.save(new PasswordResetCode(userId, passwordEncoder.encode(code), expiresAt));
        auditLogger.log(AuditAction.PASSWORD_RESET_CODE_ISSUED, USER, userId,
                membership == null ? null : membership.familyId(), null);
        return new PasswordResetCodeResponse(code, expiresAt);
    }

    /**
     * Mọi lý do không đặt lại được đều báo cùng một câu (SRS-05). Ném ApiException không hoàn tác giao dịch, để số
     * lần nhập sai vẫn được lưu.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public void reset(PasswordResetRequest request, String ip) {
        rateLimiter.acquire(ip + ' ' + request.email());
        Instant now = clock.instant();
        UUID userId = holdActiveAccount(request.email());
        PasswordResetCode code = userId == null ? null : codeRepository.findUnusedForUpdate(userId).stream()
                .filter(found -> found.isUsable(now))
                .findFirst().orElse(null);

        if (!passwordEncoder.matches(request.code(), code == null ? dummyHash : code.getCodeHash()) || code == null) {
            if (code != null) {
                code.recordFailure();
            }
            throw new ApiException(ErrorCode.VALID_001, "Email hoặc mã không đúng, hoặc mã đã hết hạn");
        }

        code.markUsed(now);
        userRepository.changePasswordIfActive(userId, passwordEncoder.encode(request.newPassword()), now);
        tokenService.revokeAll(userId);
        String role = RoleName.highestOf(userRoleRepository.findRoleNamesByUserId(userId)).name();
        auditLogger.logAs(userId, role, AuditAction.PASSWORD_RESET, USER, userId, null);
    }

    /** Null khi email không có tài khoản hoặc tài khoản đang bị khóa. Giữ dòng đó để mã chỉ được dùng một lần. */
    private UUID holdActiveAccount(String email) {
        // MySQL so email không phân biệt dấu, nên so lại đúng từng chữ.
        return userRepository.findContactByEmail(email)
                .filter(found -> found.getEmail().equals(email))
                .flatMap(found -> userRepository.findActiveByIdForUpdate(found.getId()))
                .filter(User::isActive)
                .map(User::getId)
                .orElse(null);
    }

    private String newCode() {
        return random.ints(CODE_LENGTH, 0, ALPHABET.length())
                .mapToObj(i -> String.valueOf(ALPHABET.charAt(i)))
                .collect(Collectors.joining());
    }
}

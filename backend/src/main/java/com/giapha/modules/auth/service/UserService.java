package com.giapha.modules.auth.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.modules.auth.api.UserCommand;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.auth.dto.RegisterRequest;
import com.giapha.modules.auth.dto.UserProfileResponse;
import com.giapha.modules.auth.entity.Role;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.entity.UserRole;
import com.giapha.modules.auth.entity.UserStatus;
import com.giapha.modules.auth.repository.RoleRepository;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRepository.ContactView;
import com.giapha.modules.auth.repository.UserRepository.NameView;
import com.giapha.modules.auth.repository.UserRoleRepository;
import java.time.Clock;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tài khoản: đăng ký (FR-01) và thông tin cho module khác. */
@Service
public class UserService implements UserQuery, UserCommand {

    private static final String USER = "USER";
    private static final String ACCOUNT_NOT_FOUND = "Không tìm thấy tài khoản";
    private static final String EMAIL_TAKEN = "Email đã được sử dụng";
    private static final String EMAIL_UNIQUE_KEY = "uk_users_email_active";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogger auditLogger;
    private final Clock clock;

    public UserService(UserRepository userRepository, RoleRepository roleRepository,
                       UserRoleRepository userRoleRepository, TokenService tokenService,
                       PasswordEncoder passwordEncoder, AuditLogger auditLogger, Clock clock) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.tokenService = tokenService;
        this.passwordEncoder = passwordEncoder;
        this.auditLogger = auditLogger;
        this.clock = clock;
    }

    /** Tài khoản mới ở trạng thái ACTIVE, vai trò MEMBER, chưa thuộc dòng họ nào và chưa đăng nhập. */
    @Transactional
    public UserProfileResponse register(RegisterRequest request) {
        if (userRepository.findActiveByEmail(request.email()).isPresent()) {
            throw emailTaken();
        }
        User user = saveNewUser(new User(request.email(), passwordEncoder.encode(request.password()),
                request.fullName(), request.phone(), request.dateOfBirth()));
        Role member = roleRepository.findByCode(RoleName.MEMBER)
                .orElseThrow(() -> new IllegalStateException("Thiếu vai trò MEMBER trong cơ sở dữ liệu"));
        userRoleRepository.save(new UserRole(user.getId(), member.getId()));
        auditLogger.logAs(user.getId(), RoleName.MEMBER.name(), AuditAction.USER_REGISTERED, USER, user.getId(),
                null);
        return UserProfileResponse.of(user, Set.of(RoleName.MEMBER), null);
    }

    @Override
    @Transactional(readOnly = true)
    public UserStatus getStatus(UUID userId) {
        return userRepository.findActiveById(userId)
                .map(User::getStatus)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> getFullNames(Collection<UUID> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userRepository.findNamesByIds(Set.copyOf(userIds)).stream()
                .collect(Collectors.toMap(NameView::getId, NameView::getFullName));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, UserContact> getContacts(Collection<UUID> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userRepository.findContactsByIds(Set.copyOf(userIds)).stream()
                .collect(Collectors.toMap(ContactView::getId, c -> new UserContact(c.getEmail(), c.getPhone())));
    }

    @Override
    @Transactional
    public boolean lock(UUID userId, String reason) {
        if (userRepository.lockIfActive(userId, reason, currentUserId(), clock.instant()) == 0) {
            requireExists(userId);
            return false;
        }
        tokenService.revokeAll(userId);
        auditLogger.log(AuditAction.USER_LOCKED, USER, userId, null, Map.of("reason", reason));
        return true;
    }

    @Override
    @Transactional
    public boolean unlock(UUID userId) {
        if (userRepository.unlockIfLocked(userId, currentUserId(), clock.instant()) == 0) {
            requireExists(userId);
            return false;
        }
        auditLogger.log(AuditAction.USER_UNLOCKED, USER, userId, null, null);
        return true;
    }

    private void requireExists(UUID userId) {
        if (userRepository.findNamesByIds(Set.of(userId)).isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND_001, ACCOUNT_NOT_FOUND);
        }
    }

    /** Null trong việc chạy định kỳ. */
    private static UUID currentUserId() {
        return CurrentUser.find().map(AuthenticatedUser::userId).orElse(null);
    }

    /** Hai người đăng ký cùng email cùng lúc đều qua được bước tìm email; chỉ mục UNIQUE chặn người sau. */
    private User saveNewUser(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException cause && cause.getConstraintName() != null
                    && cause.getConstraintName().contains(EMAIL_UNIQUE_KEY)) {
                throw emailTaken();
            }
            throw ex;
        }
    }

    private static ApiException emailTaken() {
        return new ApiException(ErrorCode.CONFLICT_001, EMAIL_TAKEN, Map.of("email", EMAIL_TAKEN));
    }
}

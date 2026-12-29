package com.giapha.modules.auth.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.modules.auth.dto.RegisterRequest;
import com.giapha.modules.auth.entity.Role;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.UserRole;
import com.giapha.modules.auth.repository.RoleRepository;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRoleRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Tạo Quản trị viên đầu tiên khi khởi động mà hệ thống chưa có ai (FR-88). Thiếu hoặc sai biến môi trường thì
 * chỉ cảnh báo, hệ thống vẫn chạy. Họ tên và ngày sinh là giá trị giữ chỗ, sửa sau ở trang hồ sơ (SRS-01).
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private static final String FULL_NAME = "Quản trị hệ thống";
    private static final LocalDate BIRTH_DATE = LocalDate.of(2000, 1, 1);

    private final AdminProperties properties;
    private final UserService userService;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final Validator validator;
    private final AuditLogger auditLogger;

    public AdminBootstrap(AdminProperties properties, UserService userService, UserRepository userRepository,
                          RoleRepository roleRepository, UserRoleRepository userRoleRepository, Validator validator,
                          AuditLogger auditLogger) {
        this.properties = properties;
        this.userService = userService;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.validator = validator;
        this.auditLogger = auditLogger;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRoleRepository.existsActiveUserWithRole(RoleName.SYSTEM_ADMIN)) {
            return;
        }
        if (!StringUtils.hasText(properties.email()) || !StringUtils.hasText(properties.password())) {
            log.warn("Chưa có Quản trị viên. Điền ADMIN_EMAIL và ADMIN_PASSWORD rồi khởi động lại để tạo");
            return;
        }
        RegisterRequest request =
                new RegisterRequest(FULL_NAME, properties.email(), properties.password(), BIRTH_DATE, null);
        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            log.warn("Chưa tạo được Quản trị viên từ ADMIN_EMAIL, ADMIN_PASSWORD: {}", violations.stream()
                    .map(ConstraintViolation::getMessage).sorted().collect(Collectors.joining("; ")));
            return;
        }
        // Không nâng quyền tài khoản có sẵn: người đăng ký trước bằng email này có thể không phải người quản trị.
        if (userRepository.findActiveByEmail(request.email()).isPresent()) {
            log.warn("Chưa tạo được Quản trị viên: email trong ADMIN_EMAIL đã có người dùng, hãy chọn email khác");
            return;
        }
        create(request);
        log.info("Đã tạo Quản trị viên đầu tiên");
    }

    private void create(RegisterRequest request) {
        Role admin = roleRepository.findByCode(RoleName.SYSTEM_ADMIN)
                .orElseThrow(() -> new IllegalStateException("Thiếu vai trò SYSTEM_ADMIN trong cơ sở dữ liệu"));
        UUID userId = userService.register(request).id();
        userRoleRepository.save(new UserRole(userId, admin.getId()));
        auditLogger.logAs(null, null, AuditAction.ROLE_CHANGED, "USER", userId,
                Map.of("role", RoleName.SYSTEM_ADMIN.name(), "reason", "FIRST_ADMIN"));
    }
}

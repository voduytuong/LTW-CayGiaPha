package com.giapha.modules.auth.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.web.ClientIpResolver;
import com.giapha.modules.auth.entity.AuditLog;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.repository.AuditLogRepository;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** MANDATORY: chỉ ghi được bên trong giao dịch của thao tác đang ghi nhật ký. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class AuditLoggerImpl implements AuditLogger {

    private final AuditLogRepository auditLogRepository;
    private final ClientIpResolver ipResolver;
    private final Clock clock;

    public AuditLoggerImpl(AuditLogRepository auditLogRepository, ClientIpResolver ipResolver, Clock clock) {
        this.auditLogRepository = auditLogRepository;
        this.ipResolver = ipResolver;
        this.clock = clock;
    }

    @Override
    public void log(AuditAction action, String targetType, UUID targetId, UUID familyId,
                    Map<String, Object> detail) {
        AuthenticatedUser actor = CurrentUser.find().orElse(null);
        save(actor == null ? null : actor.userId(), roleOf(actor), action, targetType, targetId, familyId, detail);
    }

    @Override
    public void logAs(UUID actorUserId, String actorRole, AuditAction action, String targetType, UUID targetId,
                      Map<String, Object> detail) {
        save(actorUserId, actorRole, action, targetType, targetId, null, detail);
    }

    private void save(UUID actorUserId, String actorRole, AuditAction action, String targetType, UUID targetId,
                      UUID familyId, Map<String, Object> detail) {
        auditLogRepository.save(new AuditLog(actorUserId, actorRole, action.name(), targetType, targetId, familyId,
                currentIp(), detail, clock.instant()));
    }

    private static String roleOf(AuthenticatedUser actor) {
        if (actor == null) {
            return null;
        }
        return (actor.isSystemAdmin() ? RoleName.SYSTEM_ADMIN : RoleName.MEMBER).name();
    }

    /** Null khi không có yêu cầu HTTP nào, ví dụ việc chạy định kỳ. */
    private String currentIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? ipResolver.resolve(attributes.getRequest())
                : null;
    }
}

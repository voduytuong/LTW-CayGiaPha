package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@IntegrationTest
class AuditLoggerIntegrationTest {

    @Autowired
    private AuditLogger auditLogger;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void recordsCallerAddressAndDetail() {
        UUID actorId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(TestLogin.authentication(actorId, "SYSTEM_ADMIN"));
        requestFrom("203.0.113.7");

        auditLogger.log(AuditAction.CONFIG_CHANGED, "SYSTEM_CONFIG", targetId, familyId,
                Map.of("key", "app.name", "newValue", "Họ Nguyễn"));

        Map<String, Object> row = rowOf(targetId);
        assertThat(row)
                .containsEntry("actor_user_id", actorId.toString())
                .containsEntry("actor_role", "SYSTEM_ADMIN")
                .containsEntry("action", "CONFIG_CHANGED")
                .containsEntry("target_type", "SYSTEM_CONFIG")
                .containsEntry("family_id", familyId.toString())
                .containsEntry("ip_address", "203.0.113.7")
                .containsEntry("new_value", "Họ Nguyễn");
    }

    @Test
    void storesTimeInUtcWhateverTheServerTimeZone() {
        UUID targetId = UUID.randomUUID();

        auditLogger.log(AuditAction.CONFIG_CHANGED, "SYSTEM_CONFIG", targetId, null, null);

        // Đọc nguyên văn chữ trong cột, để trình điều khiển MySQL không tự đổi múi giờ.
        LocalDateTime stored = LocalDateTime.parse((String) rowOf(targetId).get("created_at"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        assertThat(stored.toInstant(ZoneOffset.UTC)).isCloseTo(Instant.now(), within(10, ChronoUnit.SECONDS));
    }

    @Test
    void logAsNamesTheActorWhenNobodyIsLoggedIn() {
        UUID accountId = UUID.randomUUID();

        auditLogger.logAs(accountId, "MEMBER", AuditAction.LOGIN_SUCCESS, "USER", accountId, null);

        assertThat(rowOf(accountId))
                .containsEntry("actor_user_id", accountId.toString())
                .containsEntry("actor_role", "MEMBER");
    }

    @Test
    void withoutLoginOrRequestActorAndAddressStayEmpty() {
        // Spring Test tự gắn một yêu cầu giả; bỏ đi để giống việc chạy định kỳ.
        RequestContextHolder.resetRequestAttributes();
        UUID targetId = UUID.randomUUID();

        auditLogger.log(AuditAction.LOGIN_FAILED, "USER", targetId, null, Map.of("email", "an@example.com"));

        assertThat(rowOf(targetId))
                .containsEntry("actor_user_id", null)
                .containsEntry("actor_role", null)
                .containsEntry("ip_address", null);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void refusesToLogOutsideTheTransactionOfTheChange() {
        assertThatThrownBy(() -> auditLogger.log(AuditAction.CONFIG_CHANGED, null, null, null, null))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private Map<String, Object> rowOf(UUID targetId) {
        entityManager.flush();
        return jdbc.queryForMap("""
                SELECT actor_user_id, actor_role, action, target_type, family_id, ip_address,
                       detail ->> '$.newValue' AS new_value, CAST(created_at AS CHAR) AS created_at
                FROM audit_log WHERE target_id = ?
                """, targetId.toString());
    }

    private static void requestFrom(String realIp) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Real-IP", realIp);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}

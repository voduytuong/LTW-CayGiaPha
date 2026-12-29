package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.common.audit.AuditLogger;
import com.giapha.modules.auth.repository.RoleRepository;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRoleRepository;
import com.giapha.modules.auth.service.AdminBootstrap;
import com.giapha.modules.auth.service.AdminProperties;
import com.giapha.modules.auth.service.UserService;
import com.giapha.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Quản trị viên đầu tiên (FR-88, SRS-01): TC-AUTH-27. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class AdminBootstrapIntegrationTest {

    private static final String PASSWORD = "KhoiTao@" + UUID.randomUUID();

    private final String email = "admin-" + UUID.randomUUID() + "@example.com";

    @Autowired
    private UserService userService;
    @Autowired
    private UserRepository users;
    @Autowired
    private RoleRepository roles;
    @Autowired
    private UserRoleRepository userRoles;
    @Autowired
    private Validator validator;
    @Autowired
    private AuditLogger auditLogger;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    /** Đọc thẳng nhật ký, vì cửa sổ lệnh của Windows không hiện đúng chữ có dấu. */
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(AdminBootstrap.class);

    @AfterEach
    void stopReadingLogs() {
        logger.detachAppender(logs);
    }

    @BeforeEach
    void startWithoutAnyAdmin() {
        logs.start();
        logger.addAppender(logs);
        jdbc.update("UPDATE user_role SET deleted_at = UTC_TIMESTAMP() WHERE deleted_at IS NULL"
                + " AND role_id = (SELECT id FROM role WHERE code = 'SYSTEM_ADMIN')");
    }

    @Test
    void firstStartCreatesOneAdminWhoCanLogIn(CapturedOutput output) throws Exception {
        start("  " + email.toUpperCase() + " ", PASSWORD);

        assertThat(adminEmails()).containsExactly(email);
        Map<String, Object> account = jdbc.queryForMap(
                "SELECT full_name, CAST(date_of_birth AS CHAR) AS born, password_hash FROM users WHERE email = ?", email);
        assertThat(account).containsEntry("full_name", "Quản trị hệ thống").containsEntry("born", "2000-01-01");
        assertThat((String) account.get("password_hash")).startsWith("$2");
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.roles", Matchers.hasItem("SYSTEM_ADMIN")));
        assertThat(jdbc.queryForList("SELECT action FROM audit_log a JOIN users u ON u.id = a.target_id"
                + " WHERE u.email = ?", String.class, email)).contains("USER_REGISTERED", "ROLE_CHANGED");
        assertThat(output.getAll()).doesNotContain(PASSWORD);
    }

    @Test
    void laterStartsChangeNothing() {
        start(email, PASSWORD);

        start(email, PASSWORD);
        start("khac-" + email, PASSWORD);

        assertThat(adminEmails()).containsExactly(email);
    }

    @Test
    void missingVariableOnlyWarns(CapturedOutput output) {
        start("", PASSWORD);
        start(email, null);

        assertThat(adminEmails()).isEmpty();
        assertThat(warnings()).hasSize(2).allMatch(w -> w.contains("ADMIN_EMAIL và ADMIN_PASSWORD"));
        assertThat(output.getAll()).doesNotContain(PASSWORD);
    }

    /** Mật khẩu ngắn bị từ chối như khi đăng ký, nhưng hệ thống vẫn chạy. */
    @Test
    void weakPasswordOrWrongEmailOnlyWarns(CapturedOutput output) {
        start(email, "abc-12");
        start("khong-phai-email", PASSWORD);

        assertThat(adminEmails()).isEmpty();
        assertThat(warnings()).satisfiesExactly(
                first -> assertThat(first).contains("Mật khẩu từ 8 đến 72 ký tự"),
                second -> assertThat(second).contains("Email không đúng định dạng"));
        assertThat(output.getAll()).doesNotContain("abc-12").doesNotContain(PASSWORD);
    }

    /** Không tự nâng quyền: có thể ai đó đã đăng ký trước bằng email này với mật khẩu của họ. */
    @Test
    void existingAccountIsNotPromoted() throws Exception {
        mvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("fullName", "Người Đăng Ký Trước", "email", email,
                                "password", "MatKhauKhac@1", "dateOfBirth", "1990-01-01"))))
                .andExpect(status().isCreated());

        start(email, PASSWORD);

        assertThat(adminEmails()).isEmpty();
        assertThat(warnings()).singleElement().asString().contains("đã có người dùng");
    }

    private void start(String adminEmail, String adminPassword) {
        new AdminBootstrap(new AdminProperties(adminEmail, adminPassword), userService, users, roles, userRoles,
                validator, auditLogger).run(null);
        entityManager.flush();
    }

    private List<String> warnings() {
        return logs.list.stream().filter(event -> event.getLevel() == Level.WARN)
                .map(ILoggingEvent::getFormattedMessage).toList();
    }

    private List<String> adminEmails() {
        return jdbc.queryForList("SELECT u.email FROM users u JOIN user_role ur ON ur.user_id = u.id"
                + " JOIN role r ON r.id = ur.role_id WHERE r.code = 'SYSTEM_ADMIN' AND ur.deleted_at IS NULL",
                String.class);
    }
}

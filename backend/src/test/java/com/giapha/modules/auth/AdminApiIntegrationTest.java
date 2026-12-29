package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** API quản trị của module auth. Hiện có phần cấu hình hệ thống (FR-87). */
@IntegrationTest
class AdminApiIntegrationTest {

    private final UUID adminId = UUID.randomUUID();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void adminSeesAllConfigKeysInContractFormat() throws Exception {
        mvc.perform(get("/api/v1/admin/configs").with(TestLogin.as(adminId, "SYSTEM_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(6)))
                .andExpect(jsonPath("$.data[?(@.key == 'upload.max_image_mb')].value").value("5"))
                .andExpect(jsonPath("$.data[?(@.key == 'upload.max_image_mb')].valueType").value("INTEGER"))
                .andExpect(jsonPath("$.data[?(@.key == 'upload.max_image_mb')].description")
                        .value("Dung lượng tối đa của một ảnh, tính bằng MB"))
                .andExpect(jsonPath("$.data[0].updatedAt").isString());
    }

    @Test
    void memberIsForbiddenAndAnonymousMustLogIn() throws Exception {
        mvc.perform(get("/api/v1/admin/configs").with(TestLogin.as(UUID.randomUUID(), "MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(content().json("{\"error\": {\"code\": \"PERM_001\"}}"));
        mvc.perform(get("/api/v1/admin/configs"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json("{\"error\": {\"code\": \"AUTH_002\"}}"));
    }

    @Test
    void memberCannotChangeConfig() throws Exception {
        mvc.perform(patch("/api/v1/admin/configs").with(TestLogin.as(UUID.randomUUID(), "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\": [{\"key\": \"app.name\", \"value\": \"Đổi trộm\"}]}"))
                .andExpect(status().isForbidden());

        assertThat(storedValue("app.name")).isEqualTo("Cây gia phả");
    }

    @Test
    void changingConfigSavesValueEditorAndAuditLog() throws Exception {
        update("{\"items\": [{\"key\": \"upload.max_image_mb\", \"value\": \"4\"}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.key == 'upload.max_image_mb')].value").value("4"));

        entityManager.flush();
        assertThat(storedValue("upload.max_image_mb")).isEqualTo("4");
        assertThat(jdbc.queryForObject("SELECT updated_by FROM system_config WHERE config_key = 'upload.max_image_mb'",
                String.class)).isEqualTo(adminId.toString());
        Map<String, Object> log = jdbc.queryForMap("""
                SELECT action, detail ->> '$.key' AS config_key, detail ->> '$.oldValue' AS old_value,
                       detail ->> '$.newValue' AS new_value
                FROM audit_log WHERE actor_user_id = ?
                """, adminId.toString());
        assertThat(log).containsEntry("action", "CONFIG_CHANGED").containsEntry("config_key", "upload.max_image_mb")
                .containsEntry("old_value", "5").containsEntry("new_value", "4");
    }

    /** TC-AUTH-26. */
    @Test
    void oneWrongValueKeepsEveryKeyUnchanged() throws Exception {
        update("""
                {"items": [{"key": "app.name", "value": "Họ Nguyễn"}, {"key": "upload.max_image_mb", "value": "12"}]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": {"upload.max_image_mb": "Phải là số nguyên từ 1 đến 5"}}}
                        """, true));

        entityManager.flush();
        assertThat(storedValue("app.name")).isEqualTo("Cây gia phả");
        assertThat(storedValue("upload.max_image_mb")).isEqualTo("5");
    }

    @Test
    void unknownKeyAndEmptyListAreRejected() throws Exception {
        update("{\"items\": [{\"key\": \"app.color\", \"value\": \"red\"}]}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"error\": {\"details\": {\"app.color\": \"Khóa cấu hình không tồn tại\"}}}"));
        update("{\"items\": []}").andExpect(status().isBadRequest());
    }

    /** TC-AUTH-24. Nhật ký chỉ thêm: không có API nào sửa hoặc xóa, kể cả với Quản trị viên. */
    @Test
    void auditLogCannotBeChangedThroughApi() throws Exception {
        update("{\"items\": [{\"key\": \"upload.max_image_mb\", \"value\": \"4\"}]}").andExpect(status().isOk());
        entityManager.flush();
        String logId = jdbc.queryForObject("SELECT id FROM audit_log WHERE actor_user_id = ?", String.class,
                adminId.toString());

        for (String path : List.of("/api/v1/admin/audit-logs", "/api/v1/admin/audit-logs/" + logId)) {
            for (HttpMethod method : List.of(HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
                mvc.perform(request(method, path).with(TestLogin.as(adminId, "SYSTEM_ADMIN"))
                                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                        .andExpect(status().is4xxClientError());
            }
        }

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE id = ?", Integer.class, logId))
                .isEqualTo(1);
    }

    private ResultActions update(String body) throws Exception {
        return mvc.perform(patch("/api/v1/admin/configs").with(TestLogin.as(adminId, "SYSTEM_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String storedValue(String key) {
        return jdbc.queryForObject("SELECT config_value FROM system_config WHERE config_key = ?", String.class, key);
    }
}

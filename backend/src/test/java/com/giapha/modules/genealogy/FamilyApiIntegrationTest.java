package com.giapha.modules.genealogy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class FamilyApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void creatorBecomesFamilyHeadAndCannotCreateAnother() throws Exception {
        UUID userId = insertUser();

        create(userId, "MEMBER").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Họ Kiểm Thử"));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_verification WHERE user_id = ?"
                        + " AND role = 'BRANCH_ADMIN' AND status = 'APPROVED' AND branch_id IS NULL",
                Integer.class, userId.toString())).isEqualTo(1);
        create(userId, "MEMBER").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT_001"));
    }

    @Test
    void systemAdminCannotCreate() throws Exception {
        create(insertUser(), "SYSTEM_ADMIN").andExpect(status().isConflict());
    }

    @Test
    void otherUserCannotUpdateOrDelete() throws Exception {
        UUID familyId = insertFamily();
        UUID stranger = insertUser();

        mvc.perform(patch("/api/v1/families/" + familyId).with(TestLogin.as(stranger, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Tên khác\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/families/" + familyId).with(TestLogin.as(stranger, "MEMBER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminDeletesOnlyEmptyFamily() throws Exception {
        UUID head = insertUser();
        create(head, "MEMBER").andExpect(status().isCreated());
        String used = jdbc.queryForObject("SELECT family_id FROM member_verification WHERE user_id = ?",
                String.class, head.toString());
        UUID admin = insertUser();

        mvc.perform(delete("/api/v1/families/" + used).with(TestLogin.as(admin, "SYSTEM_ADMIN")))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/v1/families/" + insertFamily()).with(TestLogin.as(admin, "SYSTEM_ADMIN")))
                .andExpect(status().isOk());
    }

    private ResultActions create(UUID userId, String role) throws Exception {
        return mvc.perform(post("/api/v1/families").with(TestLogin.as(userId, role))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Họ Kiểm Thử\"}"));
    }

    private UUID insertUser() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), id + "@family-test.example.com");
        return id;
    }

    private UUID insertFamily() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, 'Họ thử', UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString());
        return id;
    }
}

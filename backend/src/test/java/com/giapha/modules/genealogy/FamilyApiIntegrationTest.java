package com.giapha.modules.genealogy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@IntegrationTest
class FamilyApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;

    @Test
    void creatorBecomesFamilyHeadAndCannotCreateAnother() throws Exception {
        UUID userId = insertUser();

        create(userId, "MEMBER").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Họ Kiểm Thử"));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_verification WHERE user_id = ?"
                        + " AND role = 'BRANCH_ADMIN' AND status = 'APPROVED' AND branch_id IS NULL",
                Integer.class, userId.toString())).isEqualTo(1);
        create(userId, "MEMBER").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT_001"))
                .andExpect(jsonPath("$.error.message").value("Bạn đã thuộc hoặc đang chờ duyệt vào một dòng họ"));
    }

    /** Quản trị viên tạo được nhưng không thành Trưởng họ (Bảng 2.11, SRS-18). */
    @Test
    void systemAdminCreatesWithoutBecomingHead() throws Exception {
        UUID admin = insertUser();

        create(admin, "SYSTEM_ADMIN").andExpect(status().isCreated());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_verification WHERE user_id = ?",
                Integer.class, admin.toString())).isZero();
    }

    @Test
    void blankDescriptionIsStoredAsNull() throws Exception {
        post(insertUser(), "MEMBER", "{\"name\":\"Họ Kiểm Thử\",\"description\":\"  \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.description").value(nullValue()));
    }

    @Test
    void tooLongDescriptionIsRejected() throws Exception {
        String body = "{\"name\":\"Họ Kiểm Thử\",\"description\":\"" + "a".repeat(2001) + "\"}";

        post(insertUser(), "MEMBER", body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.description").exists());
        update(insertUser(), insertFamily(), body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.description").exists());
    }

    /** Không tồn tại thì 404, thuộc dòng họ khác thì 403 (SRS-06). */
    @Test
    void unknownFamilyIsNotFound() throws Exception {
        UUID head = insertUser();
        create(head, "MEMBER").andExpect(status().isCreated());
        UUID unknown = UUID.randomUUID();

        read(head, unknown).andExpect(status().isNotFound());
        update(head, unknown, "{\"name\":\"Tên khác\"}").andExpect(status().isNotFound());
    }

    @Test
    void headOfAnotherFamilyIsDenied() throws Exception {
        UUID headA = insertUser();
        create(headA, "MEMBER").andExpect(status().isCreated());
        UUID headB = insertUser();
        create(headB, "MEMBER").andExpect(status().isCreated());
        UUID familyB = familyOf(headB);

        read(headA, familyB).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
        update(headA, familyB, "{\"name\":\"Tên khác\"}").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
        assertThat(jdbc.queryForObject("SELECT name FROM family WHERE id = ?", String.class, familyB.toString()))
                .isEqualTo("Họ Kiểm Thử");
    }

    @Test
    void familyHeadCannotDelete() throws Exception {
        UUID head = insertUser();
        create(head, "MEMBER").andExpect(status().isCreated());

        delete(head, "MEMBER", familyOf(head)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
    }

    @Test
    void adminDeletesOnlyEmptyFamily() throws Exception {
        UUID head = insertUser();
        create(head, "MEMBER").andExpect(status().isCreated());
        UUID admin = insertUser();

        delete(admin, "SYSTEM_ADMIN", familyOf(head)).andExpect(status().isConflict());
        delete(admin, "SYSTEM_ADMIN", insertFamily()).andExpect(status().isOk());
    }

    /** Thành viên gồm cả người trên cây không có tài khoản (SRS 2.6, FR-17). */
    @Test
    void familyWithPersonsButNoAccountsIsNotDeleted() throws Exception {
        UUID familyId = insertFamily();
        jdbc.update("INSERT INTO person (id, family_id, full_name, search_name, gender, birth_date, created_at,"
                        + " updated_at) VALUES (?, ?, 'Người thử', 'nguoi thu', 'MALE', '1950-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), familyId.toString());

        delete(insertUser(), "SYSTEM_ADMIN", familyId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT_001"));
    }

    @Test
    void createAndDeleteAreAudited() throws Exception {
        UUID head = insertUser();
        create(head, "MEMBER").andExpect(status().isCreated());
        UUID admin = insertUser();
        delete(admin, "SYSTEM_ADMIN", insertFamily()).andExpect(status().isOk());

        assertThat(auditActions(head)).containsExactly("FAMILY_CREATED");
        assertThat(auditActions(admin)).containsExactly("FAMILY_DELETED");
    }

    /** Danh sách để Quản trị viên chọn dòng họ (FR-84). Dòng họ đã xóa không có trong danh sách. */
    @Test
    void adminListsFamiliesPageByPage() throws Exception {
        UUID admin = insertUser();
        UUID deleted = insertFamily();
        jdbc.update("UPDATE family SET deleted_at = UTC_TIMESTAMP() WHERE id = ?", deleted.toString());
        int total = jdbc.queryForObject("SELECT COUNT(*) FROM family WHERE deleted_at IS NULL", Integer.class);
        post(admin, "SYSTEM_ADMIN", "{\"name\":\"  !! Đứng đầu danh sách\"}").andExpect(status().isCreated());

        list(admin, "SYSTEM_ADMIN", "?sort=name,asc&size=1").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("!! Đứng đầu danh sách"))
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(total + 1))
                .andExpect(jsonPath("$.totalPages").value(total + 1));
        list(admin, "SYSTEM_ADMIN", "?size=100").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == '" + deleted + "')]").isEmpty());
        list(admin, "SYSTEM_ADMIN", "?size=101").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.size").exists());
    }

    /** NFR-28: người dùng thường không được biết có những dòng họ nào khác, kể cả Trưởng họ. */
    @Test
    void onlyAdminListsFamilies() throws Exception {
        UUID head = insertUser();
        create(head, "MEMBER").andExpect(status().isCreated());

        for (UUID user : List.of(head, insertUser())) {
            list(user, "MEMBER", "").andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("PERM_001")).andExpect(jsonPath("$.data").doesNotExist());
        }
    }

    private ResultActions list(UUID userId, String role, String query) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/v1/families" + query).with(TestLogin.as(userId, role)));
    }

    private ResultActions create(UUID userId, String role) throws Exception {
        return post(userId, role, "{\"name\":\"Họ Kiểm Thử\"}");
    }

    private ResultActions post(UUID userId, String role, String body) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/families").with(TestLogin.as(userId, role))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions read(UUID userId, UUID familyId) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/v1/families/" + familyId)
                .with(TestLogin.as(userId, "MEMBER")));
    }

    private ResultActions update(UUID userId, UUID familyId, String body) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.patch("/api/v1/families/" + familyId)
                .with(TestLogin.as(userId, "MEMBER")).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions delete(UUID userId, String role, UUID familyId) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.delete("/api/v1/families/" + familyId)
                .with(TestLogin.as(userId, role)));
    }

    private UUID familyOf(UUID headId) {
        return UUID.fromString(jdbc.queryForObject("SELECT family_id FROM member_verification WHERE user_id = ?",
                String.class, headId.toString()));
    }

    private List<String> auditActions(UUID actorId) {
        // Ca kiểm thử không commit nên phải đẩy xuống MySQL trước khi đọc bằng JDBC.
        entityManager.flush();
        return jdbc.queryForList("SELECT action FROM audit_log WHERE actor_user_id = ? AND target_type = 'FAMILY'",
                String.class, actorId.toString());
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

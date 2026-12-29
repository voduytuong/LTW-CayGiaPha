package com.giapha.modules.genealogy;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@IntegrationTest
class BranchApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    private final UUID user = UUID.randomUUID();
    private int created;

    @Test
    void cycleAndNonEmptyDeleteAreRejected() throws Exception {
        UUID familyId = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, 'Họ thử', UTC_TIMESTAMP(), UTC_TIMESTAMP())", familyId.toString());
        makeHead(familyId);
        String root = create(familyId, "{\"name\":\"Chi 1\"}");
        String child = create(familyId, "{\"name\":\"Chi 1.1\",\"parentBranchId\":\"" + root + "\"}");

        send(patch("/api/v1/branches/" + root), "{\"parentBranchId\":\"" + child + "\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT_001"));
        send(delete("/api/v1/branches/" + root), "")
                .andExpect(status().isConflict());
        send(get("/api/v1/branches/" + root), "")
                .andExpect(jsonPath("$.data.parentBranchId").doesNotExist())
                .andExpect(jsonPath("$.data.memberCount").value(0))
                .andExpect(jsonPath("$.data.headHasAccount").value(false));

        send(patch("/api/v1/branches/" + child), "{\"parentBranchId\":null}").andExpect(status().isOk());
        send(delete("/api/v1/branches/" + root), "").andExpect(status().isOk());
        send(get("/api/v1/branches/" + root), "").andExpect(status().isNotFound());
    }

    @Test
    void headManagesOwnFamilyOnly() throws Exception {
        UUID own = insertFamily();
        UUID other = insertFamily();
        makeHead(own);

        send(get("/api/v1/families/" + own), "").andExpect(status().isOk());
        send(patch("/api/v1/families/" + own), "{\"name\":\"Họ đổi tên\"}").andExpect(status().isOk());
        send(post("/api/v1/families/" + other + "/branches"), "{\"name\":\"Chi lạ\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
    }

    /** Trưởng chi quản lý chi của mình và chi con, không đụng được chi khác hay cấp cả họ. */
    @Test
    void branchHeadManagesOnlyOwnSubtree() throws Exception {
        UUID familyId = insertFamily();
        makeHead(familyId);
        String own = create(familyId, "{\"name\":\"Chi 1\"}");
        String other = create(familyId, "{\"name\":\"Chi 2\"}");
        UUID branchHead = insertMember(familyId, own, "BRANCH_ADMIN");

        send(post("/api/v1/families/" + familyId + "/branches"),
                "{\"name\":\"Chi 1.1\",\"parentBranchId\":\"" + own + "\"}", branchHead)
                .andExpect(status().isCreated());
        forbidden(send(post("/api/v1/families/" + familyId + "/branches"), "{\"name\":\"Chi 3\"}", branchHead));
        forbidden(send(patch("/api/v1/branches/" + other), "{\"name\":\"Đổi\"}", branchHead));
        forbidden(send(delete("/api/v1/branches/" + other), "", branchHead));
        forbidden(send(patch("/api/v1/branches/" + own), "{\"parentBranchId\":\"" + other + "\"}", branchHead));
    }

    /** Biểu mẫu sửa gửi lại cả chi cha đang có: không phải đổi chi cha nên Trưởng chi vẫn sửa được. */
    @Test
    void branchHeadMaySendBackUnchangedParent() throws Exception {
        UUID familyId = insertFamily();
        makeHead(familyId);
        String own = create(familyId, "{\"name\":\"Chi 1\"}");
        UUID branchHead = insertMember(familyId, own, "BRANCH_ADMIN");

        send(patch("/api/v1/branches/" + own), "{\"name\":\"Chi trưởng\",\"parentBranchId\":null}", branchHead)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Chi trưởng"));
    }

    @Test
    void otherFamilyCannotReadOrChangeBranch() throws Exception {
        UUID familyId = insertFamily();
        makeHead(familyId);
        String branch = create(familyId, "{\"name\":\"Chi 1\"}");
        UUID stranger = insertMember(insertFamily(), null, "BRANCH_ADMIN");

        forbidden(send(get("/api/v1/families/" + familyId + "/branches"), "", stranger));
        forbidden(send(get("/api/v1/branches/" + branch), "", stranger));
        forbidden(send(patch("/api/v1/branches/" + branch), "{\"name\":\"Đổi\"}", stranger));
        forbidden(send(delete("/api/v1/branches/" + branch), "", stranger));
        send(get("/api/v1/branches/" + branch), "").andExpect(jsonPath("$.data.name").value("Chi 1"));
    }

    @Test
    void listsBranchesInOrderOfCreation() throws Exception {
        UUID familyId = insertFamily();
        makeHead(familyId);
        for (String name : List.of("Chi 1", "Chi 2", "Chi 10", "Chi 3")) {
            String id = create(familyId, "{\"name\":\"" + name + "\"}");
            // Mỗi chi cách nhau một phút, vì cột created_at chỉ chính xác tới giây.
            jdbc.update("UPDATE branch SET created_at = TIMESTAMPADD(MINUTE, ?, '2026-01-01') WHERE id = ?",
                    created++, id);
        }
        entityManager.clear();

        send(get("/api/v1/families/" + familyId + "/branches"), "")
                .andExpect(jsonPath("$.data[*].name").value(contains("Chi 1", "Chi 2", "Chi 10", "Chi 3")));
    }

    /** Không gửi thì giữ nguyên, gửi null thì xóa. */
    @Test
    void nullDescriptionClearsItAndMissingOneKeepsIt() throws Exception {
        UUID familyId = insertFamily();
        makeHead(familyId);
        String branch = create(familyId, "{\"name\":\"Chi 1\",\"description\":\"Mô tả\"}");

        send(patch("/api/v1/branches/" + branch), "{\"name\":\"Chi một\"}")
                .andExpect(jsonPath("$.data.description").value("Mô tả"));
        send(patch("/api/v1/branches/" + branch), "{\"description\":null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value(nullValue()));
    }

    private static void forbidden(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("PERM_001"));
    }

    private UUID insertFamily() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, 'Họ thử', UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString());
        return id;
    }

    private void makeHead(UUID familyId) {
        insertMember(user, familyId, null, "BRANCH_ADMIN");
    }

    private UUID insertMember(UUID familyId, String branchId, String role) {
        UUID id = UUID.randomUUID();
        insertMember(id, familyId, branchId, role);
        return id;
    }

    private void insertMember(UUID userId, UUID familyId, String branchId, String role) {
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                userId.toString(), userId + "@branch-test.example.com");
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, branch_id, role, status, created_at,"
                        + " updated_at) VALUES (?, ?, ?, ?, ?, 'APPROVED', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), userId.toString(), familyId.toString(), branchId, role);
    }

    private String create(UUID familyId, String body) throws Exception {
        String json = send(post("/api/v1/families/" + familyId + "/branches"), body)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.id");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return send(request, body, user);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body, UUID as) throws Exception {
        return mvc.perform(request.with(TestLogin.as(as, "MEMBER"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

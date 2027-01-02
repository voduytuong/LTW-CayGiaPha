package com.giapha.modules.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class JoinRequestApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void joinByBranchCodeOnlyOnceThenCancelAndRetry() throws Exception {
        UUID familyId = insertFamily();
        UUID branchId = insertBranch(familyId);
        UUID user = insertUser();

        String json = send(user, "MEMBER", branchId).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.familyId").value(familyId.toString()))
                .andExpect(jsonPath("$.data.branchId").value(branchId.toString()))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(json, "$.data.id");
        send(user, "MEMBER", familyId).andExpect(status().isConflict());

        cancel(insertUser(), id).andExpect(status().isForbidden());
        cancel(user, id).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED"));
        cancel(user, id).andExpect(status().isConflict());
        send(user, "MEMBER", familyId).andExpect(status().isCreated());
    }

    @Test
    void unknownCodeAndSystemAdminAreRejected() throws Exception {
        send(insertUser(), "MEMBER", UUID.randomUUID()).andExpect(status().isNotFound());
        send(insertUser(), "SYSTEM_ADMIN", insertFamily()).andExpect(status().isForbidden());
    }

    @Test
    void branchAdminSeesOnlyOwnBranchRequests() throws Exception {
        UUID familyId = insertFamily();
        UUID own = insertBranch(familyId);
        UUID other = insertBranch(familyId);
        UUID admin = insertUser();
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, branch_id, role, status,"
                        + " created_at, updated_at) VALUES (?, ?, ?, ?, 'BRANCH_ADMIN', 'APPROVED',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), admin.toString(), familyId.toString(), own.toString());
        send(insertUser(), "MEMBER", own).andExpect(status().isCreated());
        send(insertUser(), "MEMBER", other).andExpect(status().isCreated());

        mvc.perform(get("/api/v1/join-requests").with(TestLogin.as(admin, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.data[0].branchId").value(own.toString()));
        mvc.perform(get("/api/v1/join-requests").with(TestLogin.as(insertUser(), "MEMBER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void headApprovesOnceAndRejectNeedsReason() throws Exception {
        UUID familyId = insertFamily();
        UUID head = insertUser();
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, role, status, created_at,"
                        + " updated_at) VALUES (?, ?, ?, 'BRANCH_ADMIN', 'APPROVED', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), head.toString(), familyId.toString());
        String first = requestId(familyId);
        String second = requestId(familyId);

        review(insertUser(), first, "{\"status\":\"APPROVED\"}").andExpect(status().isForbidden());
        review(head, first, "{\"status\":\"APPROVED\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));
        review(head, first, "{\"status\":\"APPROVED\"}").andExpect(status().isConflict());
        review(head, second, "{\"status\":\"REJECTED\"}").andExpect(status().isBadRequest());
        review(head, second, "{\"status\":\"REJECTED\",\"rejectReason\":\"Sai mã\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.rejectReason").value("Sai mã"));
    }

    private String requestId(UUID familyId) throws Exception {
        String json = send(insertUser(), "MEMBER", familyId).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.id");
    }

    private ResultActions review(UUID user, String id, String body) throws Exception {
        return mvc.perform(patch("/api/v1/join-requests/" + id).with(TestLogin.as(user, "MEMBER"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions send(UUID user, String role, UUID code) throws Exception {
        return mvc.perform(post("/api/v1/join-requests").with(TestLogin.as(user, role))
                .contentType(MediaType.APPLICATION_JSON).content("{\"joinCode\":\"" + code + "\"}"));
    }

    private ResultActions cancel(UUID user, String id) throws Exception {
        return mvc.perform(patch("/api/v1/join-requests/" + id).with(TestLogin.as(user, "MEMBER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELLED\"}"));
    }

    private UUID insertUser() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), id + "@join-test.example.com");
        return id;
    }

    private UUID insertFamily() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, 'Họ thử', UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString());
        return id;
    }

    private UUID insertBranch(UUID familyId) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO branch (id, family_id, name, created_at, updated_at)"
                + " VALUES (?, ?, 'Chi thử', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), familyId.toString());
        return id;
    }
}

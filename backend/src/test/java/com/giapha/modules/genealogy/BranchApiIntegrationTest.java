package com.giapha.modules.genealogy;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@IntegrationTest
class BranchApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    private final UUID user = UUID.randomUUID();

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

    private UUID insertFamily() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, 'Họ thử', UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString());
        return id;
    }

    private void makeHead(UUID familyId) {
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                user.toString(), user + "@branch-test.example.com");
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, role, status, created_at,"
                        + " updated_at) VALUES (?, ?, ?, 'BRANCH_ADMIN', 'APPROVED', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), user.toString(), familyId.toString());
    }

    private String create(UUID familyId, String body) throws Exception {
        String json = send(post("/api/v1/families/" + familyId + "/branches"), body)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.id");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(TestLogin.as(user, "MEMBER"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

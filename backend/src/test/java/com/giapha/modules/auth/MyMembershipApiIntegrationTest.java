package com.giapha.modules.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Tình trạng thuộc dòng họ của người đang đăng nhập, giao diện dùng để chọn trang (FR-09, FR-10). */
@IntegrationTest
class MyMembershipApiIntegrationTest {

    private static final String NO_FAMILY = "{\"success\": true, \"data\": null}";

    private final UUID userId = UUID.randomUUID();
    private final UUID familyId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void createAccountFamilyAndBranch() {
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth, created_at,"
                        + " updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01', UTC_TIMESTAMP(),"
                        + " UTC_TIMESTAMP())",
                userId.toString(), userId + "@membership-test.example.com");
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, 'Họ Nguyễn làng Đông', UTC_TIMESTAMP(), UTC_TIMESTAMP())", familyId.toString());
        jdbc.update("INSERT INTO branch (id, family_id, name, created_at, updated_at)"
                        + " VALUES (?, ?, 'Chi hai', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                branchId.toString(), familyId.toString());
    }

    @Test
    void accountThatNeverAskedHasNoData() throws Exception {
        myMembership().andExpect(status().isOk()).andExpect(content().json(NO_FAMILY, true));
    }

    @Test
    void branchHeadSeesFamilyBranchAndRole() throws Exception {
        insertVerification(branchId, "BRANCH_ADMIN", "APPROVED", 0);

        myMembership().andExpect(status().isOk()).andExpect(content().json("""
                {"success": true, "data": {"status": "APPROVED", "familyId": "%s",
                 "familyName": "Họ Nguyễn làng Đông", "branchId": "%s", "branchName": "Chi hai",
                 "role": "BRANCH_ADMIN", "familyHead": false, "rejectReason": null, "requestId": "%s"}}
                """.formatted(familyId, branchId, jdbc.queryForObject(
                "SELECT id FROM member_verification WHERE user_id = ?", String.class, userId.toString())), true));
    }

    @Test
    void familyHeadIsMarkedAndHasNoBranch() throws Exception {
        insertVerification(null, "BRANCH_ADMIN", "APPROVED", 0);

        myMembership().andExpect(jsonPath("$.data.familyHead").value(true))
                .andExpect(jsonPath("$.data.branchId").value((Object) null))
                .andExpect(jsonPath("$.data.branchName").value((Object) null));
    }

    @Test
    void rejectedRequestShowsReasonUntilANewRequestIsSent() throws Exception {
        insertVerification(null, "MEMBER", "REJECTED", 60);
        myMembership().andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectReason").value("Sai thông tin"));

        insertVerification(null, "MEMBER", "PENDING", 0);
        myMembership().andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.familyHead").value(false))
                .andExpect(jsonPath("$.data.rejectReason").value((Object) null));
    }

    /** Thời gian lưu tròn giây: hủy rồi gửi lại ngay trong một giây vẫn phải thấy yêu cầu đang chờ. */
    @Test
    void activeRequestWinsWhenTimesAreEqual() throws Exception {
        insertVerification(null, "MEMBER", "PENDING", 0);
        insertVerification(null, "MEMBER", "CANCELLED", 0);
        insertVerification(null, "MEMBER", "CANCELLED", 0);

        myMembership().andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void deletedFamilyOrBranchDoesNotBreakTheAnswer() throws Exception {
        insertVerification(branchId, "MEMBER", "APPROVED", 0);
        jdbc.update("UPDATE branch SET deleted_at = UTC_TIMESTAMP() WHERE id = ?", branchId.toString());
        myMembership().andExpect(status().isOk()).andExpect(jsonPath("$.data.familyName").value("Họ Nguyễn làng Đông"))
                .andExpect(jsonPath("$.data.branchName").value((Object) null));

        jdbc.update("UPDATE member_verification SET status = 'REMOVED' WHERE user_id = ?", userId.toString());
        jdbc.update("UPDATE family SET deleted_at = UTC_TIMESTAMP() WHERE id = ?", familyId.toString());
        myMembership().andExpect(status().isOk()).andExpect(content().json(NO_FAMILY, true));
    }

    @Test
    void needsLogin() throws Exception {
        mvc.perform(get("/api/v1/users/me/membership")).andExpect(status().isUnauthorized());
    }

    private ResultActions myMembership() throws Exception {
        return mvc.perform(get("/api/v1/users/me/membership").with(TestLogin.as(userId, "MEMBER")));
    }

    private void insertVerification(UUID branch, String role, String status, int secondsAgo) {
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, branch_id, role, status, reject_reason,"
                        + " created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP() - INTERVAL ? SECOND,"
                        + " UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), userId.toString(), familyId.toString(),
                branch == null ? null : branch.toString(), role, status,
                "REJECTED".equals(status) ? "Sai thông tin" : null, secondsAgo);
    }
}

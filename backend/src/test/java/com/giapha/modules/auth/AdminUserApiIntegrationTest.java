package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Quản lý người dùng (FR-84, FR-12): TC-AUTH-18 đến TC-AUTH-22. */
@IntegrationTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AdminUserApiIntegrationTest {

    private static final String USERS = "/api/v1/admin/users";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TestAccounts accounts;
    private UUID admin;
    private UUID family;
    private UUID branch;
    private UUID member;

    @BeforeEach
    void createAdminAndMember() {
        accounts = new TestAccounts(jdbc);
        admin = accounts.admin("Quản trị Một");
        family = accounts.family("Họ A");
        branch = accounts.branch(family, "Chi hai");
        member = accounts.user("Nguyễn Văn Đức");
        accounts.membership(member, family, branch, "MEMBER", "APPROVED");
    }

    @AfterEach
    void deleteTestData() {
        accounts.deleteAll();
    }

    // ---------- Quyền ----------

    /** TC-AUTH-22. */
    @Test
    void familyHeadAndMembersCannotUseAnyAdminApi() throws Exception {
        UUID head = accounts.user("Trưởng họ A");
        accounts.membership(head, family, null, "BRANCH_ADMIN", "APPROVED");
        List<MockHttpServletRequestBuilder> requests = List.of(get(USERS), get(USERS + "/" + member),
                withBody(put(path(member, "lock")), Map.of("reason", "Thử")), delete(path(member, "lock")),
                put(path(member, "roles/SYSTEM_ADMIN")), delete(path(member, "roles/SYSTEM_ADMIN")),
                withBody(put(path(member, "membership")), Map.of("familyId", family, "role", "BRANCH_ADMIN")));

        for (MockHttpServletRequestBuilder request : requests) {
            mvc.perform(request.with(TestLogin.as(head, "MEMBER"))).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("PERM_001")).andExpect(jsonPath("$.data").doesNotExist());
        }
        mvc.perform(get(USERS)).andExpect(status().isUnauthorized());
        assertThat(accounts.status(member)).isEqualTo("ACTIVE");
    }

    // ---------- Danh sách ----------

    @Test
    void searchesByNameWithoutAccentsAndByEmail() throws Exception {
        UUID other = accounts.user("Nguyễn Văn Đức Anh");

        search("q=nguyen van duc").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", containsInAnyOrder(member.toString(), other.toString())))
                .andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.size").value(20));
        search("q=  NGUYỄN  văn đức anh ").andExpect(jsonPath("$.data[*].id", contains(other.toString())));
        search("q=" + member.toString().substring(0, 13).toUpperCase())
                .andExpect(jsonPath("$.data[*].id", contains(member.toString())));
        // Dấu % và _ là chữ thường, không phải ký tự đại diện.
        search("q=%25").andExpect(jsonPath("$.data", hasSize(0)));
        search("q=" + "a".repeat(101)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.q").exists());
    }

    @Test
    void rowShowsEverythingTheAdminPageNeeds() throws Exception {
        search("q=nguyen van duc").andExpect(content().json("""
                {"success": true, "page": 0, "data": [{"id": "%s", "email": "%s", "fullName": "Nguyễn Văn Đức",
                  "phone": "0900000001", "dateOfBirth": "1995-08-20", "status": "ACTIVE", "lockReason": null,
                  "roles": ["MEMBER"], "lastLoginAt": null,
                  "membership": {"status": "APPROVED", "familyId": "%s", "familyName": "Họ A", "branchId": "%s",
                                 "branchName": "Chi hai", "role": "MEMBER", "familyHead": false}}]}
                """.formatted(member, TestAccounts.emailOf(member), family, branch)))
                .andExpect(jsonPath("$.data[0].passwordHash").doesNotExist());
        mvc.perform(get(USERS + "/" + member).with(asAdmin())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.membership.branchName").value("Chi hai"));
        mvc.perform(get(USERS + "/" + UUID.randomUUID()).with(asAdmin())).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.message").value("Không tìm thấy tài khoản"));
    }

    @Test
    void filtersByStatusRoleAndFamily() throws Exception {
        UUID head = accounts.user("Nguyễn Văn Đức Trưởng");
        accounts.membership(head, family, null, "BRANCH_ADMIN", "APPROVED");
        UUID waiting = accounts.user("Nguyễn Văn Đức Chờ");
        accounts.membership(waiting, family, null, "MEMBER", "PENDING");
        UUID otherAdmin = accounts.admin("Nguyễn Văn Đức Quản Trị");
        jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Đã mất' WHERE id = ?", member.toString());

        search("q=nguyen van duc&status=LOCKED").andExpect(jsonPath("$.data[*].id", contains(member.toString())))
                .andExpect(jsonPath("$.data[0].lockReason").value("Đã mất"));
        search("q=nguyen van duc&role=SYSTEM_ADMIN")
                .andExpect(jsonPath("$.data[*].id", contains(otherAdmin.toString())));
        // Ai cũng có vai trò MEMBER; lọc "Thành viên" là tìm người không phải Quản trị viên.
        search("q=nguyen van duc&role=MEMBER").andExpect(jsonPath("$.data[*].id",
                containsInAnyOrder(member.toString(), head.toString(), waiting.toString())));
        search("familyId=" + family).andExpect(jsonPath("$.data[*].id",
                containsInAnyOrder(member.toString(), head.toString())));
        search("familyHead=true&familyId=" + family).andExpect(jsonPath("$.data[*].id", contains(head.toString())));
        search("status=KHAC").andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details.status").exists());
    }

    @Test
    void sortsAndPagesInAStableOrder() throws Exception {
        for (int i = 0; i < 5; i++) {
            accounts.user("Xếp Thứ Tự " + i);
        }
        List<String> seen = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            json.readTree(search("q=xep thu tu&size=2&page=" + page + "&sort=fullName,desc").andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data")
                    .forEach(row -> seen.add(row.get("fullName").asText()));
        }

        assertThat(seen).containsExactly("Xếp Thứ Tự 4", "Xếp Thứ Tự 3", "Xếp Thứ Tự 2", "Xếp Thứ Tự 1",
                "Xếp Thứ Tự 0");
        search("sort=passwordHash,asc").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.sort").exists());
    }

    // ---------- Khóa, mở khóa ----------

    /** TC-AUTH-18: người đang mở trang bị chặn ngay ở yêu cầu kế tiếp, đăng nhập lại cũng không được. */
    @Test
    void lockedUserIsStoppedAtTheNextRequest() throws Exception {
        String token = login(member);
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isOk());

        lock(member, "  Kiểm thử khóa ").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("LOCKED"))
                .andExpect(jsonPath("$.data.lockReason").value("Kiểm thử khóa"));

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_003"));
        tryLogin(member).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("AUTH_003"));
        assertThat(accounts.usableSessions(member)).isZero();
        assertThat(jdbc.queryForObject("SELECT actor_user_id FROM audit_log WHERE action = 'USER_LOCKED'"
                + " AND target_id = ?", String.class, member.toString())).isEqualTo(admin.toString());
        lock(member, "Lần hai").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.message").value("Tài khoản đã bị khóa từ trước"));
    }

    /** TC-AUTH-19. */
    @Test
    void lockNeedsAReason() throws Exception {
        lock(member, "  ").andExpect(status().isBadRequest()).andExpect(content().json("""
                {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                 "details": {"reason": "Cần nhập lý do khóa"}}}
                """, true));
        lock(member, "a".repeat(256)).andExpect(status().isBadRequest());

        assertThat(accounts.status(member)).isEqualTo("ACTIVE");
    }

    /** SRS-08: mở được cả tài khoản khóa vì "Đã mất" hoặc đã được thay. */
    @Test
    void unlockWorksForEveryReason() throws Exception {
        for (String reason : List.of("Đã mất", "Đã được thay bằng tài khoản khác")) {
            jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = ? WHERE id = ?", reason, member.toString());

            admin(delete(path(member, "lock"))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.data.lockReason").value(nullValue()));
        }

        admin(delete(path(member, "lock"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.message").value("Tài khoản đang hoạt động, không cần mở khóa"));
        admin(delete(path(UUID.randomUUID(), "lock"))).andExpect(status().isNotFound());
        tryLogin(member).andExpect(status().isOk());
    }

    /** TC-AUTH-20. */
    @Test
    void adminCannotLockOrDemoteThemselves() throws Exception {
        lock(admin, "Tự khóa").andExpect(status().isConflict()).andExpect(content().json("""
                {"success": false, "error": {"code": "CONFLICT_001",
                 "message": "Bạn không thể khóa tài khoản của chính mình", "details": null}}
                """, true));
        admin(delete(path(admin, "roles/SYSTEM_ADMIN"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.message").value("Bạn không thể thu quyền Quản trị viên của chính mình"));

        assertThat(accounts.status(admin)).isEqualTo("ACTIVE");
        assertThat(accounts.roles(admin)).containsExactly("MEMBER", "SYSTEM_ADMIN");
    }

    // ---------- Vai trò Quản trị viên ----------

    @Test
    void grantAndRevokeTakeEffectOnTheTokenInUse() throws Exception {
        UUID newcomer = accounts.user("Chưa có họ");
        String token = login(newcomer);
        mvc.perform(get(USERS).header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isForbidden());

        for (int i = 0; i < 2; i++) {
            // Cấp lần thứ hai giữ nguyên, không báo lỗi.
            admin(put(path(newcomer, "roles/SYSTEM_ADMIN"))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.roles", contains("MEMBER", "SYSTEM_ADMIN")));
        }
        mvc.perform(get(USERS).header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isOk());

        admin(delete(path(newcomer, "roles/SYSTEM_ADMIN"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles", contains("MEMBER")));
        mvc.perform(get(USERS).header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
        assertThat(accounts.auditActions(newcomer)).containsExactly("LOGIN_SUCCESS", "ROLE_CHANGED", "ROLE_CHANGED");
        // Thu rồi cấp lại được, dù cột UNIQUE còn dòng cũ đã xóa mềm.
        admin(put(path(newcomer, "roles/SYSTEM_ADMIN"))).andExpect(status().isOk());
    }

    /** SRS-18. */
    @Test
    void accountInOrWaitingForAFamilyCannotBecomeAdmin() throws Exception {
        UUID waiting = accounts.user("Đang chờ");
        accounts.membership(waiting, family, null, "MEMBER", "PENDING");

        for (UUID user : List.of(member, waiting)) {
            admin(put(path(user, "roles/SYSTEM_ADMIN"))).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("CONFLICT_001"));
            assertThat(accounts.roles(user)).containsExactly("MEMBER");
        }
    }

    /** Hai Quản trị viên thu quyền nhau cùng lúc: hệ thống vẫn phải còn một người. */
    @Test
    void twoAdminsRevokingEachOtherLeaveOne() throws Exception {
        UUID second = accounts.admin("Quản trị Hai");

        List<Integer> statuses = whileHolding("SELECT id FROM role WHERE code = 'SYSTEM_ADMIN' FOR UPDATE",
                () -> as(admin, delete(path(second, "roles/SYSTEM_ADMIN"))),
                () -> as(second, delete(path(admin, "roles/SYSTEM_ADMIN"))));

        assertThat(statuses).containsExactlyInAnyOrder(200, 403);
        assertThat(accounts.roles(admin).size() + accounts.roles(second).size()).isEqualTo(3);
    }

    // ---------- Gán dòng họ ----------

    /** TC-AUTH-21: có hiệu lực ngay ở yêu cầu kế tiếp, không cần đăng nhập lại. */
    @Test
    void newcomerBecomesBranchHeadImmediately() throws Exception {
        UUID newcomer = accounts.user("Người mới");
        String token = login(newcomer);

        assign(newcomer, family, branch, "BRANCH_ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.membership.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.membership.familyName").value("Họ A"))
                .andExpect(jsonPath("$.data.membership.branchName").value("Chi hai"))
                .andExpect(jsonPath("$.data.membership.role").value("BRANCH_ADMIN"))
                .andExpect(jsonPath("$.data.membership.familyHead").value(false));

        mvc.perform(get("/api/v1/users/me/membership").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.data.branchName").value("Chi hai"));
        mvc.perform(get("/api/v1/families/" + family).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT reviewed_by FROM member_verification WHERE user_id = ?", String.class,
                newcomer.toString())).isEqualTo(admin.toString());
        assertThat(jdbc.queryForMap("SELECT family_id, detail ->> '$.role' AS role FROM audit_log WHERE target_id = ?"
                + " AND action = 'MEMBERSHIP_ASSIGNED'", newcomer.toString()))
                .containsEntry("family_id", family.toString()).containsEntry("role", "BRANCH_ADMIN");
    }

    /** SRS-17: để trống chi là bổ nhiệm Trưởng họ, người cũ về Thành viên trong cùng giao dịch. */
    @Test
    void newFamilyHeadReplacesTheOldOne() throws Exception {
        UUID oldHead = accounts.user("Trưởng họ cũ");
        accounts.membership(oldHead, family, null, "BRANCH_ADMIN", "APPROVED");

        assign(member, family, null, "BRANCH_ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.membership.familyHead").value(true))
                .andExpect(jsonPath("$.data.membership.branchId").value(nullValue()));

        assertThat(headsOf(family)).containsExactly(member.toString());
        assertThat(membershipsOf(oldHead)).containsExactly("APPROVED MEMBER null");
        assertThat(membershipsOf(member)).containsExactly("APPROVED BRANCH_ADMIN null");
        assertThat(accounts.auditActions(oldHead)).containsExactly("ROLE_CHANGED");
    }

    /** Lỗi ở bước sau thì Trưởng họ cũ vẫn giữ vai trò. */
    @Test
    void failedAssignmentKeepsTheOldHead() throws Exception {
        UUID oldHead = accounts.user("Trưởng họ cũ");
        accounts.membership(oldHead, family, null, "BRANCH_ADMIN", "APPROVED");
        UUID otherAdmin = accounts.admin("Quản trị Hai");

        // SRS-18: Quản trị viên không thuộc dòng họ nào.
        assign(otherAdmin, family, null, "BRANCH_ADMIN").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.message").value("Quản trị viên hệ thống không thuộc dòng họ nào"));

        assertThat(headsOf(family)).containsExactly(oldHead.toString());
        assertThat(membershipsOf(otherAdmin)).isEmpty();
    }

    /** FR-12: chuyển sang dòng họ khác; mỗi tài khoản chỉ có một tư cách đang hiệu lực. */
    @Test
    void movingToAnotherFamilyEndsTheOldMembership() throws Exception {
        UUID otherFamily = accounts.family("Họ B");

        assign(member, otherFamily, null, "MEMBER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.membership.familyName").value("Họ B"))
                .andExpect(jsonPath("$.data.membership.branchId").value(nullValue()));

        assertThat(membershipsOf(member)).containsExactlyInAnyOrder("REMOVED MEMBER " + branch, "APPROVED MEMBER null");
    }

    @Test
    void pendingRequestIsApprovedInPlaceOrCancelled() throws Exception {
        UUID waiting = accounts.user("Đang chờ vào họ A");
        accounts.membership(waiting, family, null, "MEMBER", "PENDING");
        UUID elsewhere = accounts.user("Đang chờ vào họ B");
        accounts.membership(elsewhere, accounts.family("Họ B"), null, "MEMBER", "PENDING");

        assign(waiting, family, branch, "MEMBER").andExpect(status().isOk());
        assign(elsewhere, family, branch, "MEMBER").andExpect(status().isOk());

        assertThat(membershipsOf(waiting)).containsExactly("APPROVED MEMBER " + branch);
        assertThat(membershipsOf(elsewhere)).containsExactlyInAnyOrder("CANCELLED MEMBER null", "APPROVED MEMBER " + branch);
    }

    @Test
    void wrongBranchFamilyOrRoleIsRejected() throws Exception {
        UUID otherBranch = accounts.branch(accounts.family("Họ B"), "Chi của họ B");

        for (UUID wrong : List.of(otherBranch, UUID.randomUUID())) {
            assign(member, family, wrong, "MEMBER").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details.branchId").value("Chi không thuộc dòng họ đã chọn"));
        }
        assign(member, UUID.randomUUID(), null, "MEMBER").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.message").value("Không tìm thấy dòng họ"));
        assign(UUID.randomUUID(), family, null, "MEMBER").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.message").value("Không tìm thấy tài khoản"));
        assign(member, family, null, "SYSTEM_ADMIN").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.role").exists());
        admin(withBody(put(path(member, "membership")), Map.of())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.familyId").value("Bạn chưa chọn dòng họ"))
                .andExpect(jsonPath("$.error.details.role").value("Bạn chưa chọn vai trò"));
        assertThat(membershipsOf(member)).containsExactly("APPROVED MEMBER " + branch);
    }

    /** Hai Quản trị viên cùng đổi Trưởng họ: dòng họ vẫn chỉ có một Trưởng họ. */
    @Test
    void twoAdminsAppointingDifferentHeadsLeaveOneHead() throws Exception {
        UUID second = accounts.admin("Quản trị Hai");
        UUID candidate = accounts.user("Ứng viên");

        List<Integer> statuses = whileHolding("SELECT id FROM family WHERE id = '" + family + "' FOR UPDATE",
                () -> as(admin, assignment(member, family, null, "BRANCH_ADMIN")),
                () -> as(second, assignment(candidate, family, null, "BRANCH_ADMIN")));

        assertThat(statuses).containsExactly(200, 200);
        assertThat(headsOf(family)).hasSize(1);
    }

    // ---------- Hàm hỗ trợ ----------

    private interface Request {

        ResultActions send() throws Exception;
    }

    /** Giữ một dòng để các yêu cầu cùng dừng lại chờ, rồi thả ra một lượt. */
    private List<Integer> whileHolding(String lockingQuery, Request... requests) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests.length);
        try {
            List<Future<Integer>> responses = new TransactionTemplate(transactionManager).execute(transaction -> {
                jdbc.queryForObject(lockingQuery, String.class);
                List<Future<Integer>> waiting = new ArrayList<>();
                for (Request request : requests) {
                    waiting.add(pool.submit(() -> request.send().andReturn().getResponse().getStatus()));
                }
                try {
                    waiting.get(0).get(1000, TimeUnit.MILLISECONDS);
                } catch (TimeoutException expected) {
                    // Đang chờ khóa, đúng như cần.
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
                return waiting;
            });
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> response : responses) {
                statuses.add(response.get(20, TimeUnit.SECONDS));
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }

    private static String path(UUID userId, String action) {
        return USERS + "/" + userId + "/" + action;
    }

    private RequestPostProcessor asAdmin() {
        return TestLogin.as(admin, "SYSTEM_ADMIN");
    }

    private ResultActions as(UUID actor, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(TestLogin.as(actor, "SYSTEM_ADMIN")));
    }

    private ResultActions admin(MockHttpServletRequestBuilder request) throws Exception {
        return as(admin, request);
    }

    private ResultActions search(String query) throws Exception {
        String[] pairs = query.split("&");
        MockHttpServletRequestBuilder request = get(USERS);
        for (String pair : pairs) {
            String[] part = pair.split("=", 2);
            request.param(part[0], part[1].replace("%25", "%"));
        }
        return admin(request);
    }

    private ResultActions lock(UUID userId, String reason) throws Exception {
        return admin(withBody(put(path(userId, "lock")), Map.of("reason", reason)));
    }

    private ResultActions assign(UUID userId, UUID familyId, UUID branchId, String role) throws Exception {
        return admin(assignment(userId, familyId, branchId, role));
    }

    private MockHttpServletRequestBuilder assignment(UUID userId, UUID familyId, UUID branchId, String role)
            throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("familyId", familyId);
        body.put("branchId", branchId);
        body.put("role", role);
        return withBody(put(path(userId, "membership")), body);
    }

    private MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder request, Object body) throws Exception {
        return request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    private String login(UUID userId) throws Exception {
        return "Bearer " + json.readTree(tryLogin(userId).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString()).get("data").get("accessToken").asText();
    }

    private ResultActions tryLogin(UUID userId) throws Exception {
        return mvc.perform(withBody(post("/api/v1/auth/login"),
                Map.of("email", TestAccounts.emailOf(userId), "password", TestAccounts.PASSWORD)));
    }

    private List<String> headsOf(UUID familyId) {
        return jdbc.queryForList("SELECT user_id FROM member_verification WHERE family_id = ? AND status = 'APPROVED'"
                + " AND role = 'BRANCH_ADMIN' AND branch_id IS NULL AND deleted_at IS NULL", String.class,
                familyId.toString());
    }

    private List<String> membershipsOf(UUID userId) {
        return jdbc.queryForList("SELECT CONCAT(status, ' ', role, ' ', IFNULL(branch_id, 'null'))"
                + " FROM member_verification WHERE user_id = ? AND deleted_at IS NULL", String.class, userId.toString());
    }
}

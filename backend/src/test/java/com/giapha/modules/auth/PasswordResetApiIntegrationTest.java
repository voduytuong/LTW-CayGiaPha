package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Cấp mã và đặt lại mật khẩu bằng mã (FR-07, SRS-05): TC-AUTH-13 đến TC-AUTH-16. */
@IntegrationTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@ExtendWith(OutputCaptureExtension.class)
class PasswordResetApiIntegrationTest {

    private static final String NEW_PASSWORD = "MoiHon#2027";
    /** Mọi lý do mã không dùng được đều trả đúng một câu này, để không lộ email nào có tài khoản. */
    private static final String UNUSABLE = """
            {"success": false, "error": {"code": "VALID_001",
             "message": "Email hoặc mã không đúng, hoặc mã đã hết hạn", "details": null}}
            """;
    private static final AtomicInteger LAST_IP = new AtomicInteger();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TestAccounts accounts;
    private UUID familyId;
    private UUID head;
    private UUID member;

    @BeforeEach
    void createFamilyWithHeadAndMember() {
        accounts = new TestAccounts(jdbc);
        familyId = accounts.family("Họ A");
        head = accounts.user("Trưởng họ A");
        member = accounts.user("Thành viên A");
        accounts.membership(head, familyId, null, "BRANCH_ADMIN", "APPROVED");
        accounts.membership(member, familyId, null, "MEMBER", "APPROVED");
    }

    @AfterEach
    void deleteTestData() {
        accounts.deleteAll();
    }

    // ---------- Cấp mã ----------

    @Test
    void familyHeadIssuesACodeThatIsShownOnceAndStoredHashed() throws Exception {
        Instant before = Instant.now().minusSeconds(1);

        JsonNode data = data(issue(head, "MEMBER", member).andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store")));

        String code = data.get("code").asText();
        // Không có 0, O, 1, I, L: dễ đọc nhầm khi đọc qua điện thoại.
        assertThat(code).matches("[A-HJKMNP-Z2-9]{8}");
        assertThat(Duration.between(before, Instant.parse(data.get("expiresAt").asText())))
                .isBetween(Duration.ofMinutes(30), Duration.ofMinutes(31));
        assertThat(jdbc.queryForObject("SELECT code_hash FROM password_reset_code WHERE user_id = ?", String.class,
                member.toString())).startsWith("$2").doesNotContain(code);
        Map<String, Object> log = jdbc.queryForMap("SELECT actor_user_id, family_id, CAST(detail AS CHAR) AS detail"
                        + " FROM audit_log WHERE action = 'PASSWORD_RESET_CODE_ISSUED' AND target_id = ?", member.toString());
        assertThat(log).containsEntry("actor_user_id", head.toString()).containsEntry("family_id", familyId.toString())
                .containsEntry("detail", null);
    }

    /** TC-AUTH-16 và các vai trò không được cấp mã. */
    @Test
    void onlyTheHeadOfTheSameFamilyOrAnAdminMayIssue() throws Exception {
        UUID otherFamily = accounts.family("Họ B");
        UUID otherMember = accounts.user("Thành viên B");
        accounts.membership(otherMember, otherFamily, null, "MEMBER", "APPROVED");
        UUID branchHead = accounts.user("Trưởng chi A");
        accounts.membership(branchHead, familyId, accounts.branch(familyId, "Chi 1"), "BRANCH_ADMIN", "APPROVED");
        UUID waiting = accounts.user("Đang chờ vào họ A");
        accounts.membership(waiting, familyId, null, "MEMBER", "PENDING");
        UUID newcomer = accounts.user("Chưa có họ");

        for (UUID target : List.of(otherMember, waiting, newcomer)) {
            issue(head, "MEMBER", target).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("PERM_001"));
        }
        issue(branchHead, "MEMBER", member).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
        issue(member, "MEMBER", member).andExpect(status().isForbidden());
        issue(newcomer, "MEMBER", member).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_002"));
        mvc.perform(post("/api/v1/users/" + member + "/password-reset-codes")).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM password_reset_code WHERE user_id IN (?, ?, ?, ?)",
                Integer.class, member.toString(), otherMember.toString(), waiting.toString(), newcomer.toString())).isZero();

        UUID admin = accounts.admin("Quản trị viên");
        issue(admin, "SYSTEM_ADMIN", otherMember).andExpect(status().isCreated());
        issue(admin, "SYSTEM_ADMIN", newcomer).andExpect(status().isCreated());
    }

    @Test
    void unknownAndLockedAccountsGetNoCode() throws Exception {
        issue(head, "MEMBER", UUID.randomUUID()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.message").value("Không tìm thấy tài khoản"));

        jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Thử' WHERE id = ?", member.toString());
        issue(head, "MEMBER", member).andExpect(status().isConflict()).andExpect(content().json("""
                {"success": false, "error": {"code": "CONFLICT_001",
                 "message": "Tài khoản đang bị khóa, cần mở khóa trước khi cấp mã", "details": null}}
                """, true));
    }

    @Test
    void newCodeCancelsTheOldOne() throws Exception {
        String old = issuedCode();
        String current = issuedCode();

        reset(old).andExpect(status().isBadRequest()).andExpect(content().json(UNUSABLE, true));
        reset(current).andExpect(status().isOk());
    }

    // ---------- Đặt lại mật khẩu ----------

    /** TC-AUTH-13. */
    @Test
    void codeChangesPasswordOnceAndEndsEverySession() throws Exception {
        login(TestAccounts.PASSWORD).andExpect(status().isOk());
        String code = issuedCode();

        // Người nhập có thể gõ chữ thường và khoảng trắng ở giữa như lúc được đọc cho.
        reset(" " + code.substring(0, 4).toLowerCase() + " " + code.substring(4)).andExpect(status().isOk())
                .andExpect(content().json("{\"success\": true, \"data\": null}", true));

        assertThat(accounts.usableSessions(member)).isZero();
        login(TestAccounts.PASSWORD).andExpect(status().isUnauthorized());
        login(NEW_PASSWORD).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT actor_user_id FROM audit_log WHERE action = 'PASSWORD_RESET'"
                + " AND target_id = ?", String.class, member.toString())).isEqualTo(member.toString());
        reset(code).andExpect(status().isBadRequest()).andExpect(content().json(UNUSABLE, true));
    }

    /** TC-AUTH-14. */
    @Test
    void fifthWrongCodeCancelsTheRightOne() throws Exception {
        String code = issuedCode();
        for (int i = 0; i < 5; i++) {
            reset(wrongCode(code)).andExpect(status().isBadRequest()).andExpect(content().json(UNUSABLE, true));
        }

        reset(code).andExpect(status().isBadRequest()).andExpect(content().json(UNUSABLE, true));
        login(TestAccounts.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void fourWrongCodesStillLeaveOneChance() throws Exception {
        String code = issuedCode();
        for (int i = 0; i < 4; i++) {
            reset(wrongCode(code)).andExpect(status().isBadRequest());
        }

        reset(code).andExpect(status().isOk());
    }

    /** TC-AUTH-15. */
    @Test
    void expiredCodeIsUnusable() throws Exception {
        String code = issuedCode();
        jdbc.update("UPDATE password_reset_code SET expires_at = UTC_TIMESTAMP() - INTERVAL 1 SECOND WHERE user_id = ?",
                member.toString());

        reset(code).andExpect(status().isBadRequest()).andExpect(content().json(UNUSABLE, true));
        login(TestAccounts.PASSWORD).andExpect(status().isOk());
    }

    /** SRS-05: không lộ email nào có tài khoản, tài khoản nào đang bị khóa, ai từng xin mã. */
    @Test
    void unknownEmailLockedAccountAndMissingCodeLookTheSame() throws Exception {
        String code = issuedCode();
        jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Thử' WHERE id = ?", member.toString());

        reset(code).andExpect(status().isBadRequest()).andExpect(content().json(UNUSABLE, true));
        reset(nextIp(), "khong.co@account-test.example.com", code, NEW_PASSWORD).andExpect(status().isBadRequest())
                .andExpect(content().json(UNUSABLE, true));
        reset(nextIp(), TestAccounts.emailOf(head), code, NEW_PASSWORD).andExpect(status().isBadRequest())
                .andExpect(content().json(UNUSABLE, true));
        assertThat(accounts.status(member)).isEqualTo("LOCKED");
    }

    @Test
    void invalidFormDoesNotUseUpAnAttempt() throws Exception {
        String code = issuedCode();

        reset(nextIp(), TestAccounts.emailOf(member), code, "ngan").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.newPassword").value("Mật khẩu từ 8 đến 72 ký tự"));
        reset(nextIp(), TestAccounts.emailOf(member), "ABC", NEW_PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.code").value("Mã gồm 8 ký tự"));
        mvc.perform(post("/api/v1/auth/password-resets").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"error": {"details": {"email": "Bạn chưa nhập email", "code": "Bạn chưa nhập mã đặt lại",
                                               "newPassword": "Bạn chưa nhập mật khẩu mới"}}}
                        """));

        assertThat(jdbc.queryForObject("SELECT failed_attempts FROM password_reset_code WHERE user_id = ?",
                Integer.class, member.toString())).isZero();
    }

    /** NFR-19: 5 lần mỗi phút theo cặp IP và email, đếm riêng với đăng nhập. */
    @Test
    void sixthResetInAMinuteIsLimited() throws Exception {
        String ip = nextIp();
        String email = TestAccounts.emailOf(head);
        for (int i = 0; i < 5; i++) {
            reset(ip, email, "AAAAAAAA", NEW_PASSWORD).andExpect(status().isBadRequest());
        }

        String retryAfter = reset(ip, email, "AAAAAAAA", NEW_PASSWORD).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("RATE_001"))
                .andReturn().getResponse().getHeader(HttpHeaders.RETRY_AFTER);

        assertThat(Integer.parseInt(retryAfter)).isBetween(1, 60);
        reset(nextIp(), email, "AAAAAAAA", NEW_PASSWORD).andExpect(status().isBadRequest());
    }

    /** Hai yêu cầu dùng cùng một mã cùng lúc thì chỉ một yêu cầu đổi được mật khẩu. */
    @Test
    void oneCodeUsedTwiceAtOnceWorksOnlyOnce() throws Exception {
        String code = issuedCode();

        List<Integer> statuses = requestsWhileAccountIsHeld(
                () -> reset(nextIp(), TestAccounts.emailOf(member), code, "MatKhauMot#1"),
                () -> reset(nextIp(), TestAccounts.emailOf(member), code, "MatKhauHai#2"));

        assertThat(statuses).containsExactlyInAnyOrder(200, 400);
        assertThat(accounts.auditActions(member)).containsOnlyOnce("PASSWORD_RESET");
    }

    /** Bấm cấp mã hai lần cùng lúc thì chỉ mã cấp sau cùng còn dùng được. */
    @Test
    void twoCodesIssuedAtOnceLeaveOneUsable() throws Exception {
        List<Integer> statuses = requestsWhileAccountIsHeld(
                () -> issue(head, "MEMBER", member), () -> issue(head, "MEMBER", member));

        assertThat(statuses).containsExactly(201, 201);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM password_reset_code WHERE user_id = ?"
                + " AND deleted_at IS NULL AND used_at IS NULL", Integer.class, member.toString())).isEqualTo(1);
    }

    /** NFR-15: mã và mật khẩu mới không nằm trong log hay nhật ký. */
    @Test
    void codeAndNewPasswordNeverReachLogs(CapturedOutput output) throws Exception {
        String code = issuedCode();
        reset(nextIp(), TestAccounts.emailOf(member), code, "ngắn").andExpect(status().isBadRequest());
        reset(code).andExpect(status().isOk());

        String details = String.join("\n", jdbc.queryForList("SELECT COALESCE(CAST(detail AS CHAR), '') FROM audit_log"
                + " WHERE target_id = ?", String.class, member.toString()));
        for (String secret : List.of(code, NEW_PASSWORD)) {
            assertThat(output.getAll()).doesNotContain(secret);
            assertThat(details).doesNotContain(secret);
        }
    }

    // ---------- Hàm hỗ trợ ----------

    private interface Request {

        ResultActions send() throws Exception;
    }

    /** Giữ dòng tài khoản để hai yêu cầu cùng dừng lại chờ, rồi thả ra một lượt. */
    private List<Integer> requestsWhileAccountIsHeld(Request... requests) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests.length);
        try {
            List<Future<Integer>> responses = new TransactionTemplate(transactionManager).execute(transaction -> {
                jdbc.queryForObject("SELECT id FROM users WHERE id = ? FOR UPDATE", String.class, member.toString());
                List<Future<Integer>> waiting = new ArrayList<>();
                for (Request request : requests) {
                    waiting.add(pool.submit(() -> request.send().andReturn().getResponse().getStatus()));
                }
                try {
                    waiting.get(0).get(1500, TimeUnit.MILLISECONDS);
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

    private String issuedCode() throws Exception {
        return data(issue(head, "MEMBER", member).andExpect(status().isCreated())).get("code").asText();
    }

    private static String wrongCode(String code) {
        return (code.charAt(0) == 'A' ? 'B' : 'A') + code.substring(1);
    }

    private ResultActions issue(UUID actor, String role, UUID target) throws Exception {
        return mvc.perform(post("/api/v1/users/" + target + "/password-reset-codes").with(TestLogin.as(actor, role)));
    }

    /** Mỗi lần một địa chỉ IP khác, để không chạm giới hạn 5 lần mỗi phút. */
    private ResultActions reset(String code) throws Exception {
        return reset(nextIp(), TestAccounts.emailOf(member), code, NEW_PASSWORD);
    }

    private ResultActions reset(String ip, String email, String code, String newPassword) throws Exception {
        return mvc.perform(post("/api/v1/auth/password-resets").header("X-Real-IP", ip)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "code", code, "newPassword", newPassword))));
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").header("X-Real-IP", nextIp())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", TestAccounts.emailOf(member), "password", password))));
    }

    private static String nextIp() {
        int n = LAST_IP.incrementAndGet();
        return "198.51." + n / 250 + "." + (n % 250 + 1);
    }

    private JsonNode data(ResultActions response) throws Exception {
        return json.readTree(response.andReturn().getResponse().getContentAsString()).get("data");
    }
}

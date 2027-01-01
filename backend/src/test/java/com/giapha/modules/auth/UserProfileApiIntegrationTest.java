package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.time.LocalDate;
import java.time.ZoneId;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Hồ sơ cá nhân và đổi mật khẩu (FR-05, FR-09): TC-AUTH-11, TC-AUTH-12, TC-AUTH-17. */
@IntegrationTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class UserProfileApiIntegrationTest {

    private static final String NEW_PASSWORD = "MoiHon#202";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TestAccounts accounts;
    private UUID userId;

    @BeforeEach
    void createAccount() {
        accounts = new TestAccounts(jdbc);
        userId = accounts.user("Nguyễn Văn An");
    }

    @AfterEach
    void deleteTestData() {
        accounts.deleteAll();
    }

    // ---------- Xem hồ sơ ----------

    @Test
    void profileShowsAccountRolesFamilyAndBranch() throws Exception {
        UUID family = accounts.family("Họ Nguyễn làng Đông");
        UUID branch = accounts.branch(family, "Chi hai");
        accounts.membership(userId, family, branch, "BRANCH_ADMIN", "APPROVED");

        myProfile().andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(userId.toString()))
                .andExpect(jsonPath("$.data.email").value(TestAccounts.emailOf(userId)))
                .andExpect(jsonPath("$.data.fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data.phone").value("0900000001"))
                .andExpect(jsonPath("$.data.dateOfBirth").value("1995-08-20"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.roles", contains("MEMBER")))
                .andExpect(jsonPath("$.data.membership.familyName").value("Họ Nguyễn làng Đông"))
                .andExpect(jsonPath("$.data.membership.branchName").value("Chi hai"))
                .andExpect(jsonPath("$.data.membership.role").value("BRANCH_ADMIN"))
                .andExpect(jsonPath("$.data.lastLoginAt").value(nullValue()))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.lockReason").doesNotExist());
    }

    @Test
    void profileOfSomeoneWithoutFamilyHasNoMembershipAndNeedsLogin() throws Exception {
        myProfile().andExpect(status().isOk()).andExpect(jsonPath("$.data.membership").value(nullValue()));

        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    // ---------- Sửa hồ sơ ----------

    /** TC-AUTH-17, lần 1. Trường không gửi thì giữ nguyên. */
    @Test
    void changesOnlyTheFieldsThatWereSent() throws Exception {
        update("{\"fullName\": \"  Nguyễn Văn Đức \"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Nguyễn Văn Đức"))
                .andExpect(jsonPath("$.data.phone").value("0900000001"))
                .andExpect(jsonPath("$.data.dateOfBirth").value("1995-08-20"));
        update("{\"phone\": \"0900000002\", \"dateOfBirth\": \"1994-01-02\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Nguyễn Văn Đức"))
                .andExpect(jsonPath("$.data.phone").value("0900000002"))
                .andExpect(jsonPath("$.data.dateOfBirth").value("1994-01-02"));

        Map<String, Object> row = jdbc.queryForMap("SELECT search_name, updated_by FROM users WHERE id = ?",
                userId.toString());
        assertThat(row).containsEntry("search_name", "nguyen van duc").containsEntry("updated_by", userId.toString());
        assertThat(accounts.auditActions(userId)).containsExactly("USER_UPDATED", "USER_UPDATED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"phone\": null}", "{\"phone\": \"  \"}"})
    void emptyPhoneRemovesIt(String body) throws Exception {
        update(body).andExpect(status().isOk()).andExpect(jsonPath("$.data.phone").value(nullValue()));
    }

    /** TC-AUTH-17, lần 2. */
    @Test
    void birthDateUnderSixteenIsRejectedAndKept() throws Exception {
        LocalDate fifteen = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).minusYears(16).plusDays(1);

        update("{\"fullName\": \"Tên Mới\", \"dateOfBirth\": \"" + fifteen + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": {"dateOfBirth": "Ngày sinh phải đủ 16 tuổi trở lên"}}}
                        """, true));

        myProfile().andExpect(jsonPath("$.data.dateOfBirth").value("1995-08-20"))
                .andExpect(jsonPath("$.data.fullName").value("Nguyễn Văn An"));
    }

    @Test
    void emailAndUnknownFieldsCannotBeChanged() throws Exception {
        update("{\"fullName\": \"Tên Mới\", \"email\": \"khac@example.com\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"))
                .andExpect(jsonPath("$.error.details.email").value("Email không đổi được ở phiên bản này"));
        update("{\"status\": \"ACTIVE\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.status").value("Không sửa được trường này"));

        myProfile().andExpect(jsonPath("$.data.fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data.email").value(TestAccounts.emailOf(userId)));
    }

    @Test
    void invalidAndEmptyFormsAreRejected() throws Exception {
        update("{\"fullName\": \" \", \"phone\": \"" + "0".repeat(21) + "\"}").andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": {"fullName": "Bạn chưa nhập họ tên", "phone": "Số điện thoại tối đa 20 ký tự"}}}
                        """, true));
        update("{\"fullName\": \"" + "a".repeat(151) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.fullName").value("Họ tên tối đa 150 ký tự"));
        update("{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("VALID_001"));
        assertThat(accounts.auditActions(userId)).isEmpty();
    }

    /** Sửa hồ sơ không được ghi đè trạng thái vừa bị khóa bằng bản đọc cũ. */
    @Test
    void accountLockedWhileSavingStaysLocked() throws Exception {
        List<Integer> statuses = requestWhile(
                () -> jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Thử' WHERE id = ?",
                        userId.toString()),
                () -> update("{\"fullName\": \"Tên Mới\"}").andReturn().getResponse().getStatus());

        assertThat(statuses).containsExactly(403);
        assertThat(accounts.status(userId)).isEqualTo("LOCKED");
        assertThat(accounts.lockReason(userId)).isEqualTo("Thử");
    }

    // ---------- Đổi mật khẩu ----------

    /** TC-AUTH-11. */
    @Test
    void changingPasswordSignsOutEveryDevice() throws Exception {
        JsonNode laptop = login(TestAccounts.PASSWORD);
        JsonNode phone = login(TestAccounts.PASSWORD);

        mvc.perform(put("/api/v1/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + laptop.get("accessToken").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passwords(TestAccounts.PASSWORD, NEW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"success\": true, \"data\": null}", true));

        for (JsonNode device : List.of(laptop, phone)) {
            send("/api/v1/auth/refresh", Map.of("refreshToken", device.get("refreshToken").asText()))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error.code").value("AUTH_002"));
        }
        tryLogin(TestAccounts.PASSWORD).andExpect(status().isUnauthorized());
        tryLogin(NEW_PASSWORD).andExpect(status().isOk());
        assertThat(accounts.auditActions(userId)).contains("PASSWORD_CHANGED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE target_id = ? AND CAST(detail AS CHAR)"
                + " LIKE ?", Integer.class, userId.toString(), "%" + NEW_PASSWORD + "%")).isZero();
    }

    /** TC-AUTH-12. */
    @Test
    void wrongCurrentPasswordChangesNothing() throws Exception {
        login(TestAccounts.PASSWORD);

        changePassword("SaiMatKhau#1", NEW_PASSWORD).andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": {"currentPassword": "Mật khẩu hiện tại không đúng"}}}
                        """, true));
        // BCrypt bỏ qua phần sau byte thứ 72 nên mật khẩu quá dài phải bị coi là sai.
        changePassword("a".repeat(200), NEW_PASSWORD).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.currentPassword").value("Mật khẩu hiện tại không đúng"));

        assertThat(accounts.usableSessions(userId)).isEqualTo(1);
        assertThat(accounts.auditActions(userId)).containsExactly("LOGIN_SUCCESS");
        tryLogin(TestAccounts.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void newPasswordFollowsTheSameRulesAsRegistration() throws Exception {
        changePassword(TestAccounts.PASSWORD, "ngan").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.newPassword").value("Mật khẩu từ 8 đến 72 ký tự"));
        changePassword(TestAccounts.PASSWORD, "ậ".repeat(40)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.newPassword")
                        .value("Mật khẩu quá dài, hãy bớt ký tự hoặc bớt chữ có dấu"));
        mvc.perform(put("/api/v1/users/me/password").with(TestLogin.as(userId, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"error": {"details": {"currentPassword": "Bạn chưa nhập mật khẩu hiện tại",
                                               "newPassword": "Bạn chưa nhập mật khẩu mới"}}}
                        """));
        tryLogin(TestAccounts.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void accountLockedWhileChangingPasswordStaysLocked() throws Exception {
        List<Integer> statuses = requestWhile(
                () -> jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Thử' WHERE id = ?",
                        userId.toString()),
                () -> changePassword(TestAccounts.PASSWORD, NEW_PASSWORD).andReturn().getResponse().getStatus());

        assertThat(statuses).containsExactly(403);
        assertThat(accounts.status(userId)).isEqualTo("LOCKED");
        assertThat(accounts.auditActions(userId)).isEmpty();
    }

    /** Mật khẩu vừa được đặt lại thì người chỉ biết mật khẩu cũ không đổi đè lên được. */
    @Test
    void passwordResetWhileChangingIsNotOverwritten() throws Exception {
        List<Integer> statuses = requestWhile(
                () -> jdbc.update("UPDATE users SET password_hash = 'bam-moi' WHERE id = ?", userId.toString()),
                () -> changePassword(TestAccounts.PASSWORD, NEW_PASSWORD).andReturn().getResponse().getStatus());

        assertThat(statuses).containsExactly(400);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM users WHERE id = ?", String.class,
                userId.toString())).isEqualTo("bam-moi");
    }

    // ---------- Hàm hỗ trợ ----------

    private ResultActions myProfile() throws Exception {
        return mvc.perform(get("/api/v1/users/me").with(TestLogin.as(userId, "MEMBER")));
    }

    private ResultActions update(String body) throws Exception {
        return mvc.perform(patch("/api/v1/users/me").with(TestLogin.as(userId, "MEMBER"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions changePassword(String current, String next) throws Exception {
        return mvc.perform(put("/api/v1/users/me/password").with(TestLogin.as(userId, "MEMBER"))
                .contentType(MediaType.APPLICATION_JSON).content(passwords(current, next)));
    }

    private String passwords(String current, String next) throws Exception {
        return json.writeValueAsString(Map.of("currentPassword", current, "newPassword", next));
    }

    private JsonNode login(String password) throws Exception {
        return json.readTree(tryLogin(password).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("data");
    }

    private ResultActions tryLogin(String password) throws Exception {
        return send("/api/v1/auth/login", Map.of("email", TestAccounts.emailOf(userId), "password", password));
    }

    private ResultActions send(String path, Map<String, String> body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private interface Request {

        int send() throws Exception;
    }

    /** Gửi yêu cầu khi giao dịch kia chưa xác nhận, đợi nó dừng lại chờ khóa rồi mới xác nhận. */
    private List<Integer> requestWhile(Runnable uncommittedWork, Request request) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Integer> response = new TransactionTemplate(transactionManager).execute(transaction -> {
                uncommittedWork.run();
                Future<Integer> waiting = pool.submit(request::send);
                try {
                    waiting.get(1500, TimeUnit.MILLISECONDS);
                } catch (TimeoutException expected) {
                    // Đang chờ khóa, đúng như cần.
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
                return waiting;
            });
            return List.of(response.get(20, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }
}

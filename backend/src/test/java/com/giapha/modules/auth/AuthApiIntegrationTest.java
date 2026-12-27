package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.support.IntegrationTest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Đăng ký, đăng nhập (FR-01, FR-02): TC-AUTH-01 đến TC-AUTH-06.
 * Không bọc giao dịch của kiểm thử, để thấy đúng dữ liệu còn lại sau khi API trả lỗi; dữ liệu thử tự xóa sau mỗi ca.
 */
@IntegrationTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@ExtendWith(OutputCaptureExtension.class)
class AuthApiIntegrationTest {

    private static final String DOMAIN = "@auth-test.example.com";
    private static final String PASSWORD = "MatKhau@2026";
    private static final String WRONG_LOGIN = """
            {"success": false, "error": {"code": "AUTH_001", "message": "Email hoặc mật khẩu không đúng", "details": null}}
            """;
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final String email = "u" + UUID.randomUUID().toString().substring(0, 8) + DOMAIN;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    @AfterEach
    void deleteTestAccounts() {
        String ids = "(SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "')";
        jdbc.update("DELETE FROM audit_log WHERE target_id IN " + ids + " OR detail ->> '$.email' LIKE '%" + DOMAIN + "'");
        jdbc.update("DELETE FROM refresh_token WHERE user_id IN " + ids);
        jdbc.update("DELETE FROM user_role WHERE user_id IN " + ids);
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
    }

    // ---------- Đăng ký ----------

    /** TC-AUTH-01. */
    @Test
    void registersWithNormalizedEmailAndMemberRole() throws Exception {
        register(Map.of("email", "  " + email.toUpperCase() + " ", "fullName", "  Lê Văn Cường "))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").isString())
                .andExpect(jsonPath("$.data.email").value(email))
                .andExpect(jsonPath("$.data.fullName").value("Lê Văn Cường"))
                .andExpect(jsonPath("$.data.phone").value(nullValue()))
                .andExpect(jsonPath("$.data.dateOfBirth").value("1995-08-20"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.roles", contains("MEMBER")))
                .andExpect(jsonPath("$.data.membership").value(nullValue()))
                .andExpect(jsonPath("$.data.lastLoginAt").value(nullValue()))
                .andExpect(jsonPath("$.data.createdAt").value(endsWith("Z")))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());

        Map<String, Object> user = jdbc.queryForMap("SELECT search_name, password_hash, phone FROM users WHERE email = ?", email);
        assertThat(user).containsEntry("search_name", "le van cuong").containsEntry("phone", null);
        assertThat((String) user.get("password_hash")).startsWith("$2").doesNotContain(PASSWORD);
        assertThat(auditActions()).containsExactly("USER_REGISTERED");
        login(email, PASSWORD).andExpect(status().isOk());
    }

    /** TC-AUTH-02. */
    @Test
    void rejectsEmailThatDiffersOnlyInCase() throws Exception {
        register(Map.of()).andExpect(status().isCreated());

        register(Map.of("email", email.toUpperCase()))
                .andExpect(status().isConflict())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "CONFLICT_001", "message": "Email đã được sử dụng",
                         "details": {"email": "Email đã được sử dụng"}}}
                        """, true));
        assertThat(countUsers()).isEqualTo(1);
    }

    @Test
    void twoRegistrationsAtTheSameTimeCreateOneAccount() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Integer>> calls = Stream.generate(() -> pool.submit(() -> {
                start.await();
                return register(Map.of()).andReturn().getResponse().getStatus();
            })).limit(2).toList();
            start.countDown();

            assertThat(List.of(calls.get(0).get(), calls.get(1).get())).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(countUsers()).isEqualTo(1);
    }

    /** TC-AUTH-03. */
    @Test
    void requiresSixteenYearsOfAgeCountedToTheDay() throws Exception {
        LocalDate sixteenToday = TODAY.minusYears(16);

        register(Map.of("dateOfBirth", sixteenToday.plusDays(1).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": {"dateOfBirth": "Bạn cần từ 16 tuổi trở lên để đăng ký"}}}
                        """, true));
        assertThat(countUsers()).isZero();
        register(Map.of("dateOfBirth", sixteenToday.toString())).andExpect(status().isCreated());
    }

    /** TC-AUTH-04. */
    @ParameterizedTest
    @ValueSource(ints = {7, 73})
    void rejectsPasswordOutsideLengthLimit(int length) throws Exception {
        register(Map.of("password", "a".repeat(length)))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": {"password": "Mật khẩu từ 8 đến 72 ký tự"}}}
                        """, true));
    }

    /** TC-AUTH-04. */
    @ParameterizedTest
    @ValueSource(ints = {8, 72})
    void acceptsPasswordAtLengthLimit(int length) throws Exception {
        String password = "a".repeat(length);
        register(Map.of("password", password)).andExpect(status().isCreated());
        login(email, password).andExpect(status().isOk());
    }

    /** SRS-39: 40 chữ "ậ" là 40 ký tự nhưng 120 byte, vượt giới hạn 72 byte của BCrypt. */
    @Test
    void accentedPasswordOverSeventyTwoBytesIsInvalidNotServerError() throws Exception {
        String password = "ậ".repeat(40);

        register(Map.of("password", password))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"))
                .andExpect(jsonPath("$.error.details.password")
                        .value("Mật khẩu quá dài, hãy bớt ký tự hoặc bớt chữ có dấu"));

        register(Map.of()).andExpect(status().isCreated());
        login(email, password).andExpect(status().isUnauthorized()).andExpect(content().json(WRONG_LOGIN, true));
        login(email, "a".repeat(200)).andExpect(status().isUnauthorized()).andExpect(content().json(WRONG_LOGIN, true));
    }

    /** BCrypt bỏ qua phần sau byte thứ 72, nên phải tự chặn mật khẩu dài hơn mật khẩu thật. */
    @Test
    void extraCharactersAfterSeventyTwoBytesDoNotLogIn() throws Exception {
        String password = "a".repeat(72);
        register(Map.of("password", password)).andExpect(status().isCreated());

        login(email, password + "x").andExpect(status().isUnauthorized()).andExpect(content().json(WRONG_LOGIN, true));
    }

    @Test
    void reportsEveryInvalidFieldAtOnce() throws Exception {
        register(Map.of("fullName", " ", "email", "khong-phai-email", "password", "ngan",
                "dateOfBirth", TODAY.toString(), "phone", "0".repeat(21)))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ", "details": {
                          "fullName": "Bạn chưa nhập họ tên",
                          "email": "Email không đúng định dạng",
                          "password": "Mật khẩu từ 8 đến 72 ký tự",
                          "dateOfBirth": "Bạn cần từ 16 tuổi trở lên để đăng ký",
                          "phone": "Số điện thoại tối đa 20 ký tự"}}}
                        """, true));
    }

    @Test
    void reportsMissingFieldsAndImpossibleBirthDate() throws Exception {
        send("/api/v1/users", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"error": {"details": {"fullName": "Bạn chưa nhập họ tên", "email": "Bạn chưa nhập email",
                          "password": "Bạn chưa nhập mật khẩu", "dateOfBirth": "Bạn chưa nhập ngày sinh"}}}
                        """));
        register(Map.of("dateOfBirth", "0001-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.dateOfBirth").value("Ngày sinh không hợp lệ"));
    }

    // ---------- Đăng nhập ----------

    /** TC-AUTH-05. */
    @Test
    void loginReturnsTokensWithContractLifetimes() throws Exception {
        register(Map.of()).andExpect(status().isCreated());
        Instant before = Instant.now();

        JsonNode data = json.readTree(login("  " + email.toUpperCase(), PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(email))
                .andExpect(jsonPath("$.data.user.fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.data.user.roles", contains("MEMBER")))
                .andReturn().getResponse().getContentAsString()).get("data");

        JsonNode claims = json.readTree(Base64.getUrlDecoder()
                .decode(data.get("accessToken").asText().split("\\.")[1]));
        assertThat(claims.get("exp").asLong() - claims.get("iat").asLong()).isEqualTo(15 * 60);
        assertThat(claims.get("sub").asText()).isEqualTo(data.get("user").get("id").asText());

        Map<String, Object> stored = jdbc.queryForMap("""
                SELECT token_hash, TIMESTAMPDIFF(SECOND, created_at, expires_at) AS lifetime, revoked_at
                FROM refresh_token WHERE user_id = ?
                """, claims.get("sub").asText());
        assertThat((String) stored.get("token_hash")).matches("[0-9a-f]{64}")
                .isNotEqualTo(data.get("refreshToken").asText());
        assertThat(stored).containsEntry("lifetime", 7L * 24 * 3600).containsEntry("revoked_at", null);
        assertThat(jdbc.queryForObject("SELECT TIMESTAMPDIFF(SECOND, last_login_at, UTC_TIMESTAMP()) FROM users WHERE email = ?",
                Long.class, email)).isBetween(-1L, 30L);
        assertThat(before).isBefore(Instant.ofEpochSecond(claims.get("exp").asLong()));
        assertThat(auditActions()).containsExactlyInAnyOrder("USER_REGISTERED", "LOGIN_SUCCESS");
        assertThat(jdbc.queryForObject("SELECT actor_user_id FROM audit_log WHERE action = 'LOGIN_SUCCESS' AND target_id = ?",
                String.class, claims.get("sub").asText())).isEqualTo(claims.get("sub").asText());
    }

    /** TC-AUTH-06. Nhật ký vẫn còn dù API trả lỗi. */
    @Test
    void wrongPasswordAndUnknownEmailLookIdenticalAndAreLogged() throws Exception {
        register(Map.of()).andExpect(status().isCreated());
        String unknown = "khong.co" + DOMAIN;

        String wrongPassword = login(email, "SaiMatKhau@1").andExpect(status().isUnauthorized())
                .andExpect(content().json(WRONG_LOGIN, true)).andReturn().getResponse().getContentAsString();
        String unknownEmail = login(unknown, PASSWORD).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownEmail).isEqualTo(wrongPassword);
        assertThat(jdbc.queryForList("""
                SELECT detail ->> '$.email' FROM audit_log
                WHERE action = 'LOGIN_FAILED' AND actor_user_id IS NULL AND detail ->> '$.email' LIKE ?
                """, String.class, "%" + DOMAIN)).containsExactlyInAnyOrder(email, unknown);
    }

    /** Collation của MySQL coi chữ có dấu bằng chữ không dấu; tên đăng nhập thì phải đúng từng chữ. */
    @Test
    void accentedVariantOfEmailCannotLogIn() throws Exception {
        register(Map.of()).andExpect(status().isCreated());

        login(email.replaceFirst("^u", "ú"), PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void lockedAccountIsToldOnlyAfterCorrectPassword() throws Exception {
        register(Map.of()).andExpect(status().isCreated());
        jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Kiểm thử' WHERE email = ?", email);

        login(email, "SaiMatKhau@1").andExpect(status().isUnauthorized()).andExpect(content().json(WRONG_LOGIN, true));
        login(email, PASSWORD).andExpect(status().isForbidden()).andExpect(content().json("""
                {"success": false, "error": {"code": "AUTH_003",
                 "message": "Tài khoản đã bị khóa, hãy liên hệ Trưởng họ hoặc Quản trị viên", "details": null}}
                """, true));

        assertThat(auditActions()).contains("LOGIN_FAILED", "LOGIN_BLOCKED").doesNotContain("LOGIN_SUCCESS");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token t JOIN users u ON u.id = t.user_id WHERE u.email = ?",
                Integer.class, email)).isZero();
    }

    @Test
    void invalidLoginFormIsBadRequest() throws Exception {
        login("khong-phai-email", "").andExpect(status().isBadRequest()).andExpect(content().json("""
                {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                 "details": {"email": "Email không đúng định dạng", "password": "Bạn chưa nhập mật khẩu"}}}
                """, true));
    }

    @Test
    void passwordAndTokensNeverReachLogsOrAuditLog(CapturedOutput output) throws Exception {
        String secret = "BiMat-" + UUID.randomUUID();
        register(Map.of("password", "ngắn")).andExpect(status().isBadRequest());
        register(Map.of("password", secret)).andExpect(status().isCreated());
        login(email, secret + "x").andExpect(status().isUnauthorized());
        JsonNode data = json.readTree(login(email, secret).andReturn().getResponse().getContentAsString()).get("data");

        String auditDetails = String.join("\n", jdbc.queryForList(
                "SELECT COALESCE(CAST(detail AS CHAR), '') FROM audit_log", String.class));
        for (String sensitive : List.of(secret, data.get("accessToken").asText(), data.get("refreshToken").asText())) {
            assertThat(output.getAll()).doesNotContain(sensitive);
            assertThat(auditDetails).doesNotContain(sensitive);
        }
    }

    // ---------- Hàm hỗ trợ ----------

    private ResultActions register(Map<String, String> changes) throws Exception {
        Map<String, String> body = new HashMap<>(Map.of("fullName", "Nguyễn Văn An", "email", email,
                "password", PASSWORD, "dateOfBirth", "1995-08-20"));
        body.putAll(changes);
        return send("/api/v1/users", json.writeValueAsString(body));
    }

    private ResultActions login(String loginEmail, String password) throws Exception {
        return send("/api/v1/auth/login", json.writeValueAsString(Map.of("email", loginEmail, "password", password)));
    }

    private ResultActions send(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private int countUsers() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
    }

    private List<String> auditActions() {
        return jdbc.queryForList("SELECT a.action FROM audit_log a JOIN users u ON u.id = a.target_id WHERE u.email = ?",
                String.class, email);
    }
}

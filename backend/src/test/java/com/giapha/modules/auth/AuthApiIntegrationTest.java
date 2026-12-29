package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.support.IntegrationTest;
import java.net.URI;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Đăng ký, đăng nhập, làm mới token, đăng xuất (FR-01 đến FR-04): TC-AUTH-01 đến TC-AUTH-06, TC-AUTH-08, TC-AUTH-09.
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
    private static final String LOGIN_AGAIN = """
            {"success": false, "error": {"code": "AUTH_002", "message": "Phiên đăng nhập đã hết hạn", "details": null}}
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
        JsonNode data = data(login(email, secret));
        refresh(data.get("refreshToken").asText()).andExpect(status().isOk());

        String auditDetails = String.join("\n", jdbc.queryForList(
                "SELECT COALESCE(CAST(detail AS CHAR), '') FROM audit_log", String.class));
        for (String sensitive : List.of(secret, data.get("accessToken").asText(), data.get("refreshToken").asText())) {
            assertThat(output.getAll()).doesNotContain(sensitive);
            assertThat(auditDetails).doesNotContain(sensitive);
        }
    }

    // ---------- Làm mới token ----------

    /** TC-AUTH-08. */
    @Test
    void refreshReturnsNewPairAndOldTokenStopsWorking() throws Exception {
        JsonNode first = registerAndLogin();

        JsonNode second = data(refresh(first.get("refreshToken").asText()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user").doesNotExist()));

        assertThat(second.get("refreshToken").asText()).isNotEqualTo(first.get("refreshToken").asText());
        assertThat(claimsOf(second).get("sub")).isEqualTo(claimsOf(first).get("sub"));
        assertThat(claimsOf(second).get("roles")).isEqualTo(claimsOf(first).get("roles"));
        assertThat(claimsOf(second).get("sid")).isNotEqualTo(claimsOf(first).get("sid"));
        refresh(first.get("refreshToken").asText()).andExpect(status().isUnauthorized())
                .andExpect(content().json(LOGIN_AGAIN, true));
        refresh(second.get("refreshToken").asText()).andExpect(status().isOk());

        assertThat(jdbc.queryForList("SELECT token_hash FROM refresh_token t JOIN users u ON u.id = t.user_id"
                + " WHERE u.email = ?", String.class, email)).hasSize(3)
                .allSatisfy(hash -> assertThat(hash).matches("[0-9a-f]{64}"));
    }

    @Test
    void twoRefreshesAtTheSameTimeSucceedOnlyOnce() throws Exception {
        String refreshToken = registerAndLogin().get("refreshToken").asText();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Integer>> calls = Stream.generate(() -> pool.submit(() -> {
                start.await();
                return refresh(refreshToken).andReturn().getResponse().getStatus();
            })).limit(2).toList();
            start.countDown();

            assertThat(List.of(calls.get(0).get(), calls.get(1).get())).containsExactlyInAnyOrder(200, 401);
        } finally {
            pool.shutdownNow();
        }
        assertThat(usableSessions()).isEqualTo(1);
    }

    @Test
    void expiredAndUnknownRefreshTokensAreRejected() throws Exception {
        String refreshToken = registerAndLogin().get("refreshToken").asText();
        jdbc.update("UPDATE refresh_token t JOIN users u ON u.id = t.user_id"
                + " SET t.expires_at = UTC_TIMESTAMP() - INTERVAL 1 SECOND WHERE u.email = ?", email);

        for (String token : List.of(refreshToken, "khong-phai-token")) {
            refresh(token).andExpect(status().isUnauthorized()).andExpect(content().json(LOGIN_AGAIN, true));
        }
    }

    @Test
    void lockedAccountCannotRefresh() throws Exception {
        String refreshToken = registerAndLogin().get("refreshToken").asText();
        jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Kiểm thử' WHERE email = ?", email);

        refresh(refreshToken).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("AUTH_003"));
    }

    @Test
    void refreshWithoutTokenIsBadRequest() throws Exception {
        for (String body : List.of("{}", "{\"refreshToken\": \" \"}")) {
            send("/api/v1/auth/refresh", body).andExpect(status().isBadRequest()).andExpect(content().json("""
                    {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                     "details": {"refreshToken": "Không được để trống"}}}
                    """, true));
        }
    }

    /** SRS-03: 30 lần mỗi phút cho mỗi địa chỉ IP, đếm cả lần gửi token sai. */
    @Test
    void refreshIsLimitedPerAddress() throws Exception {
        for (int i = 0; i < 30; i++) {
            refreshFrom("203.0.113.30").andExpect(status().isUnauthorized());
        }

        String retryAfter = refreshFrom("203.0.113.30").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("RATE_001"))
                .andReturn().getResponse().getHeader(HttpHeaders.RETRY_AFTER);
        assertThat(Integer.parseInt(retryAfter)).isBetween(1, 60);
        refreshFrom("203.0.113.31").andExpect(status().isUnauthorized());

        // Viết đường dẫn ở dạng mã hóa vẫn tới đúng API này nên cũng phải bị đếm.
        mvc.perform(post(URI.create("/api/v1/auth/%72efresh")).header("X-Real-IP", "203.0.113.30")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\": \"khong-phai-token\"}"))
                .andExpect(status().isTooManyRequests());
    }

    // ---------- Đăng xuất ----------

    /** TC-AUTH-09. Chỉ thu hồi phiên của thiết bị đang dùng. */
    @Test
    void logoutEndsOnlyTheCurrentSession() throws Exception {
        JsonNode phone = registerAndLogin();
        JsonNode laptop = data(login(email, PASSWORD));

        logout(phone).andExpect(status().isOk())
                .andExpect(content().json("{\"success\": true, \"data\": null}", true));

        refresh(phone.get("refreshToken").asText()).andExpect(status().isUnauthorized())
                .andExpect(content().json(LOGIN_AGAIN, true));
        refresh(laptop.get("refreshToken").asText()).andExpect(status().isOk());
    }

    @Test
    void logoutTwiceIsHarmlessButNeedsLogin() throws Exception {
        JsonNode session = registerAndLogin();

        logout(session).andExpect(status().isOk());
        logout(session).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/auth/sessions/current")).andExpect(status().isUnauthorized());
    }

    // ---------- Hàm hỗ trợ ----------

    private JsonNode registerAndLogin() throws Exception {
        register(Map.of()).andExpect(status().isCreated());
        return data(login(email, PASSWORD).andExpect(status().isOk()));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return send("/api/v1/auth/refresh", json.writeValueAsString(Map.of("refreshToken", refreshToken)));
    }

    private ResultActions refreshFrom(String ip) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").header("X-Real-IP", ip)
                .contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\": \"khong-phai-token\"}"));
    }

    private ResultActions logout(JsonNode session) throws Exception {
        return mvc.perform(delete("/api/v1/auth/sessions/current")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.get("accessToken").asText()));
    }

    private JsonNode data(ResultActions response) throws Exception {
        return json.readTree(response.andReturn().getResponse().getContentAsString()).get("data");
    }

    private JsonNode claimsOf(JsonNode session) throws Exception {
        return json.readTree(Base64.getUrlDecoder().decode(session.get("accessToken").asText().split("\\.")[1]));
    }

    private int usableSessions() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token t JOIN users u ON u.id = t.user_id"
                + " WHERE u.email = ? AND t.revoked_at IS NULL", Integer.class, email);
    }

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

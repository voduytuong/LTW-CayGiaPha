package com.giapha.common.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Bốn bước kiểm tra quyền của FR-08, gọi API bằng access token thật: đăng nhập, tài khoản hoạt động,
 * thuộc dòng họ, vai trò và phạm vi. Dùng API dòng họ (FR-17) làm ví dụ.
 */
@IntegrationTest
class PermissionMatrixIntegrationTest {

    private static final String LOGIN_AGAIN = """
            {"success": false, "error": {"code": "AUTH_002", "message": "Phiên đăng nhập đã hết hạn", "details": null}}
            """;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private JwtProperties jwtProperties;

    private UUID familyA;
    private UUID familyB;

    @BeforeEach
    void createTwoFamilies() {
        familyA = insertFamily();
        familyB = insertFamily();
    }

    // ---------- Bước 1: đăng nhập ----------

    /** TC-AUTH-10. */
    @Test
    void missingTamperedAndExpiredTokensAreRejectedWithoutData() throws Exception {
        UUID head = insertMember(familyA, null, "BRANCH_ADMIN");
        String valid = token(head, "MEMBER");
        char last = valid.charAt(valid.length() - 2);
        String tampered = valid.substring(0, valid.length() - 2) + (last == 'A' ? 'B' : 'A')
                + valid.charAt(valid.length() - 1);

        read(familyA, null).andExpect(status().isUnauthorized()).andExpect(content().json(LOGIN_AGAIN, true));
        read(familyA, tampered).andExpect(status().isUnauthorized()).andExpect(content().json(LOGIN_AGAIN, true));
        read(familyA, expiredToken(head)).andExpect(status().isUnauthorized())
                .andExpect(content().json(LOGIN_AGAIN, true));
        read(familyA, valid).andExpect(status().isOk());
    }

    @Test
    void tokenOfDeletedAccountIsRejected() throws Exception {
        UUID head = insertMember(familyA, null, "BRANCH_ADMIN");
        jdbc.update("UPDATE users SET deleted_at = UTC_TIMESTAMP() WHERE id = ?", head.toString());

        read(familyA, token(head, "MEMBER")).andExpect(status().isUnauthorized())
                .andExpect(content().json(LOGIN_AGAIN, true));
    }

    /** Trình duyệt còn giữ token cũ vẫn phải đăng ký, đăng nhập, xem tài liệu API được. */
    @Test
    void staleTokenDoesNotBreakPublicPaths() throws Exception {
        UUID locked = insertMember(familyA, null, "MEMBER");
        jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Kiểm thử' WHERE id = ?", locked.toString());

        for (String stale : List.of("khong.phai.token", token(locked, "MEMBER"))) {
            mvc.perform(withToken(post("/api/v1/auth/login"), stale).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\": \"khong.co@example.com\", \"password\": \"MatKhau@2026\"}"))
                    .andExpect(jsonPath("$.error.code").value("AUTH_001"));
            mvc.perform(withToken(get("/actuator/health"), stale)).andExpect(status().isOk());
        }
    }

    // ---------- Bước 2: tài khoản đang hoạt động ----------

    @Test
    void lockedAccountIsStoppedAtNextRequestEvenWithValidToken() throws Exception {
        UUID head = insertMember(familyA, null, "BRANCH_ADMIN");
        String token = token(head, "MEMBER");
        read(familyA, token).andExpect(status().isOk());

        jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Kiểm thử' WHERE id = ?", head.toString());
        // Hai yêu cầu trong ca này chung một giao dịch; bỏ bản đã đọc để yêu cầu sau đọc lại như khi chạy thật.
        entityManager.clear();

        read(familyA, token).andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("AUTH_003"));
    }

    // ---------- Bước 3: thuộc dòng họ ----------

    @Test
    void accountNotYetApprovedGetsPerm002() throws Exception {
        UUID newcomer = insertUser();
        UUID waiting = insertUser();
        insertVerification(waiting, familyA, null, "MEMBER", "PENDING");

        read(familyA, token(newcomer, "MEMBER")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_002"));
        read(familyA, token(waiting, "MEMBER")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_002"));
    }

    /** NFR-17: người của dòng họ A không vào được dữ liệu dòng họ B. */
    @Test
    void familyHeadOfOneFamilyCannotReadOrChangeAnother() throws Exception {
        String headOfA = token(insertMember(familyA, null, "BRANCH_ADMIN"), "MEMBER");

        read(familyB, headOfA).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001")).andExpect(jsonPath("$.data").doesNotExist());
        rename(familyB, headOfA).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
    }

    // ---------- Bước 4: vai trò ----------

    @Test
    void onlyFamilyHeadChangesFamilyInformation() throws Exception {
        UUID branch = insertBranch(familyA);
        String head = token(insertMember(familyA, null, "BRANCH_ADMIN"), "MEMBER");
        String branchHead = token(insertMember(familyA, branch, "BRANCH_ADMIN"), "MEMBER");
        String member = token(insertMember(familyA, branch, "MEMBER"), "MEMBER");

        for (String token : List.of(head, branchHead, member)) {
            read(familyA, token).andExpect(status().isOk());
        }
        rename(familyA, member).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
        rename(familyA, branchHead).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
        rename(familyA, head).andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("Tên mới"));
    }

    @Test
    void systemAdminReadsAndChangesEveryFamily() throws Exception {
        String admin = token(insertAdmin(), "SYSTEM_ADMIN");

        for (UUID family : List.of(familyA, familyB)) {
            read(family, admin).andExpect(status().isOk());
            rename(family, admin).andExpect(status().isOk());
        }
    }

    /** Vai trò đọc từ cơ sở dữ liệu ở mỗi yêu cầu, không theo token đã cấp: cấp hay thu quyền đều có hiệu lực ngay. */
    @Test
    void systemRoleFollowsTheDatabaseNotTheToken() throws Exception {
        UUID admin = insertAdmin();
        String issuedBeforeGrant = token(admin, "MEMBER");
        String issuedBeforeRevoke = token(admin, "SYSTEM_ADMIN");
        read(familyA, issuedBeforeGrant).andExpect(status().isOk());

        jdbc.update("UPDATE user_role SET deleted_at = UTC_TIMESTAMP() WHERE user_id = ?", admin.toString());

        read(familyA, issuedBeforeRevoke).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_002"));
    }

    // ---------- Hàm hỗ trợ ----------

    private ResultActions read(UUID familyId, String token) throws Exception {
        return mvc.perform(withToken(get("/api/v1/families/" + familyId), token));
    }

    private ResultActions rename(UUID familyId, String token) throws Exception {
        return mvc.perform(withToken(patch("/api/v1/families/" + familyId), token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Tên mới\"}"));
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
        return token == null ? request : request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private String token(UUID userId, String role) {
        return jwtService.createAccessToken(userId, UUID.randomUUID(), Set.of(role), 15);
    }

    private String expiredToken(UUID userId) {
        return Jwts.builder().subject(userId.toString()).claim("typ", "access")
                .claim("sid", UUID.randomUUID().toString()).claim("roles", List.of("MEMBER"))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(jwtProperties.secret().getBytes(StandardCharsets.UTF_8)),
                        Jwts.SIG.HS256)
                .compact();
    }

    private UUID insertMember(UUID familyId, UUID branchId, String role) {
        UUID userId = insertUser();
        insertVerification(userId, familyId, branchId, role, "APPROVED");
        return userId;
    }

    private void insertVerification(UUID userId, UUID familyId, UUID branchId, String role, String status) {
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, branch_id, role, status, created_at,"
                        + " updated_at) VALUES (?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), userId.toString(), familyId.toString(),
                branchId == null ? null : branchId.toString(), role, status);
    }

    private UUID insertUser() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth, created_at,"
                        + " updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01', UTC_TIMESTAMP(),"
                        + " UTC_TIMESTAMP())",
                id.toString(), id + "@permission-test.example.com");
        return id;
    }

    private UUID insertAdmin() {
        UUID id = insertUser();
        jdbc.update("INSERT INTO user_role (id, user_id, role_id, created_at, updated_at)"
                + " SELECT UUID(), ?, id, UTC_TIMESTAMP(), UTC_TIMESTAMP() FROM role WHERE code = 'SYSTEM_ADMIN'",
                id.toString());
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

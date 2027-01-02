package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Giới hạn đăng nhập 5 lần mỗi phút theo cặp IP và email (FR-06, SRS-03, SRS-04): TC-AUTH-07. */
@IntegrationTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class LoginLimitIntegrationTest {

    private static final String IP = "203.0.113.50";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper json;

    private TestAccounts accounts;
    private UUID userId;

    @BeforeEach
    void createAccount() {
        accounts = new TestAccounts(jdbc);
        userId = accounts.user("Người thử");
    }

    @AfterEach
    void deleteTestData() {
        accounts.deleteAll();
    }

    @Test
    void sixthLoginInAMinuteIsBlockedEvenWithTheRightPassword() throws Exception {
        String email = TestAccounts.emailOf(userId);
        for (int i = 0; i < 5; i++) {
            // Viết hoa hay thêm khoảng trắng vẫn là cùng một email.
            login(IP, i % 2 == 0 ? email : " " + email.toUpperCase(), "SaiMatKhau#1").andExpect(status().isUnauthorized());
        }

        String retryAfter = login(IP, email, TestAccounts.PASSWORD).andExpect(status().isTooManyRequests())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "RATE_001",
                         "message": "Bạn thao tác quá nhanh, vui lòng thử lại sau", "details": null}}
                        """, true))
                .andReturn().getResponse().getHeader(HttpHeaders.RETRY_AFTER);

        assertThat(Integer.parseInt(retryAfter)).isBetween(1, 60);
        assertThat(accounts.usableSessions(userId)).isZero();
        List<Map<String, Object>> blocked = jdbc.queryForList("""
                SELECT actor_user_id, ip_address, detail ->> '$.reason' AS reason, detail ->> '$.email' AS email
                FROM audit_log WHERE action = 'LOGIN_BLOCKED' AND detail ->> '$.email' = ?
                """, email);
        assertThat(blocked).hasSize(1);
        assertThat(blocked.get(0)).containsEntry("reason", "RATE_LIMITED").containsEntry("ip_address", IP)
                .containsEntry("actor_user_id", null);
    }

    /** Người dùng khác chung mạng và chính chủ ở nơi khác không bị khóa lây. */
    @Test
    void otherAddressesAndOtherAccountsAreNotAffected() throws Exception {
        UUID neighbour = accounts.user("Hàng xóm");
        for (int i = 0; i < 5; i++) {
            login(IP, TestAccounts.emailOf(userId), "SaiMatKhau#1").andExpect(status().isUnauthorized());
        }

        login("203.0.113.51", TestAccounts.emailOf(userId), TestAccounts.PASSWORD).andExpect(status().isOk());
        login(IP, TestAccounts.emailOf(neighbour), TestAccounts.PASSWORD).andExpect(status().isOk());
    }

    private ResultActions login(String ip, String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").header("X-Real-IP", ip).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", password))));
    }
}

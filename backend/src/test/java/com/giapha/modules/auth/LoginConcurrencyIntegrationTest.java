package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.giapha.support.IntegrationTest;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Đăng nhập khi dòng tài khoản đang được giao dịch khác dùng (FR-02). Mỗi ca giữ một giao dịch chưa xác nhận để
 * các yêu cầu đăng nhập phải chờ, nhờ vậy kết quả lần nào cũng như nhau.
 */
@IntegrationTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class LoginConcurrencyIntegrationTest {

    private static final String PASSWORD = "MatKhauThu#2026";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private final String userId = UUID.randomUUID().toString();
    private final String email = userId + "@login-concurrency.example.com";

    @BeforeEach
    void insertUser() {
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, ?, 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                userId, email, passwordEncoder.encode(PASSWORD));
    }

    @AfterEach
    void deleteTestData() {
        jdbc.update("DELETE FROM refresh_token WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM audit_log WHERE target_id = ?", userId);
        jdbc.update("DELETE FROM users WHERE id = ?", userId);
    }

    /** Thêm refresh token rồi mới sửa dòng tài khoản thì hai lần đăng nhập chờ khóa của nhau, một lần trả 500. */
    @Test
    void twoLoginsOfOneAccountAtOnce_bothSucceed() throws Exception {
        List<Integer> statuses = loginWhile(2,
                () -> jdbc.queryForObject("SELECT id FROM users WHERE id = ? FOR SHARE", String.class, userId));

        assertThat(statuses).containsExactly(200, 200);
        assertThat(count("SELECT COUNT(*) FROM refresh_token WHERE user_id = ?")).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM users WHERE id = ? AND last_login_at IS NOT NULL")).isEqualTo(1);
    }

    /** Đăng nhập không được ghi đè trạng thái vừa bị khóa bằng bản đọc cũ. */
    @Test
    void accountLockedDuringLogin_isRejectedAndStaysLocked() throws Exception {
        List<Integer> statuses = loginWhile(1,
                () -> jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Thử' WHERE id = ?", userId));

        assertThat(count("SELECT COUNT(*) FROM users WHERE id = ? AND status = 'LOCKED' AND lock_reason = 'Thử'"))
                .isEqualTo(1);
        assertThat(statuses).containsExactly(403);
        assertThat(count("SELECT COUNT(*) FROM refresh_token WHERE user_id = ?")).isZero();
        assertThat(count("SELECT COUNT(*) FROM audit_log WHERE target_id = ? AND action = 'LOGIN_BLOCKED'"))
                .isEqualTo(1);
    }

    /** So mật khẩu xong mà mật khẩu vừa bị đổi thì không được cấp phiên: phiên đó sẽ sống sau lần thu hồi (FR-05). */
    @Test
    void passwordChangedDuringLogin_isRejectedWithoutSession() throws Exception {
        String newHash = passwordEncoder.encode("MatKhauKhac#2026");
        List<Integer> statuses = loginWhile(1,
                () -> jdbc.update("UPDATE users SET password_hash = ? WHERE id = ?", newHash, userId));

        assertThat(statuses).containsExactly(401);
        assertThat(count("SELECT COUNT(*) FROM refresh_token WHERE user_id = ?")).isZero();
        assertThat(count("SELECT COUNT(*) FROM audit_log WHERE target_id = ? AND action = 'LOGIN_FAILED'")).isEqualTo(1);
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class, userId);
    }

    /** Gửi các yêu cầu đăng nhập khi giao dịch kia chưa xác nhận, đợi chúng dừng lại chờ khóa rồi mới xác nhận. */
    private List<Integer> loginWhile(int logins, Runnable uncommittedWork) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}";
        ExecutorService pool = Executors.newFixedThreadPool(logins);
        try {
            List<Future<Integer>> responses = new TransactionTemplate(transactionManager).execute(transaction -> {
                uncommittedWork.run();
                List<Future<Integer>> waiting = IntStream.range(0, logins)
                        .mapToObj(i -> pool.submit(() -> mvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON).content(body))
                                .andReturn().getResponse().getStatus()))
                        .toList();
                waiting.forEach(LoginConcurrencyIntegrationTest::letItReachTheLock);
                return waiting;
            });
            return responses.stream().map(LoginConcurrencyIntegrationTest::await).toList();
        } finally {
            pool.shutdownNow();
        }
    }

    private static void letItReachTheLock(Future<Integer> response) {
        try {
            response.get(1500, TimeUnit.MILLISECONDS);
        } catch (TimeoutException expected) {
            // Đang chờ khóa, đúng như cần.
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static Integer await(Future<Integer> response) {
        try {
            return response.get(20, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}

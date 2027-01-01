package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.auth.api.UserCommand;
import com.giapha.modules.auth.dto.LoginRequest;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.service.AuthService;
import com.giapha.modules.auth.service.TokenService;
import com.giapha.support.IntegrationTest;
import java.util.Map;
import java.util.Set;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Khóa, mở khóa tài khoản từ module khác (FR-13, FR-29, FR-84). Không bọc giao dịch của kiểm thử. */
@IntegrationTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class UserCommandIntegrationTest {

    @Autowired
    private UserCommand userCommand;
    @Autowired
    private AuthService authService;
    @Autowired
    private TokenService tokenService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactionManager;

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
    void lockingEndsEverySessionAndIsLogged() {
        UUID other = accounts.user("Người khác");
        login(userId);
        login(userId);
        login(other);

        assertThat(userCommand.lock(userId, "Đã mất")).isTrue();

        assertThat(accounts.status(userId)).isEqualTo("LOCKED");
        assertThat(accounts.lockReason(userId)).isEqualTo("Đã mất");
        assertThat(accounts.usableSessions(userId)).isZero();
        assertThat(accounts.usableSessions(other)).isEqualTo(1);
        Map<String, Object> log = jdbc.queryForMap("SELECT target_type, detail ->> '$.reason' AS reason FROM audit_log"
                + " WHERE target_id = ? AND action = 'USER_LOCKED'", userId.toString());
        assertThat(log).containsEntry("target_type", "USER").containsEntry("reason", "Đã mất");
    }

    /** Module khác đánh dấu đã mất rồi gặp lỗi: tài khoản không được khóa, người dùng không bị đăng xuất. */
    @Test
    void lockIsUndoneWhenTheCallerFails() {
        login(userId);

        assertThatThrownBy(() -> new TransactionTemplate(transactionManager).executeWithoutResult(transaction -> {
            userCommand.lock(userId, "Đã mất");
            throw new IllegalStateException("Bước sau bị lỗi");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(accounts.status(userId)).isEqualTo("ACTIVE");
        assertThat(accounts.usableSessions(userId)).isEqualTo(1);
        assertThat(accounts.auditActions(userId)).containsExactly("LOGIN_SUCCESS");
    }

    /** Người bị khóa vì vi phạm rồi mới được ghi đã mất: thao tác ghi đã mất vẫn chạy tiếp. */
    @Test
    void lockingTwiceKeepsTheFirstReason() {
        userCommand.lock(userId, "Vi phạm");

        assertThat(userCommand.lock(userId, "Đã mất")).isFalse();

        assertThat(accounts.lockReason(userId)).isEqualTo("Vi phạm");
        assertThat(accounts.auditActions(userId)).containsExactly("USER_LOCKED");
    }

    @Test
    void unlockingClearsTheReasonAndIsLoggedOnce() {
        userCommand.lock(userId, "Đã mất");

        assertThat(userCommand.unlock(userId)).isTrue();
        assertThat(userCommand.unlock(userId)).isFalse();

        assertThat(accounts.status(userId)).isEqualTo("ACTIVE");
        assertThat(accounts.lockReason(userId)).isNull();
        assertThat(accounts.auditActions(userId)).containsExactly("USER_LOCKED", "USER_UNLOCKED");
    }

    @Test
    void unknownAccountIsNotFound() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> userCommand.lock(unknown, "Đã mất")).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.NOT_FOUND_001));
        assertThatThrownBy(() -> userCommand.unlock(unknown)).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.NOT_FOUND_001));
    }

    /**
     * Khóa đúng lúc trình duyệt đang làm mới token: hai giao dịch không được chờ khóa của nhau, và phiên vừa cấp
     * cũng phải bị thu hồi.
     */
    @Test
    void sessionRefreshedWhileLockingIsEndedToo() throws Exception {
        String refreshToken = login(userId);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> locking = new TransactionTemplate(transactionManager).execute(transaction -> {
                tokenService.consume(refreshToken);
                Future<Boolean> waiting = pool.submit(() -> userCommand.lock(userId, "Đã mất"));
                letItReachTheLock(waiting);
                User user = userRepository.findActiveById(userId).orElseThrow();
                tokenService.issue(user, Set.of(RoleName.MEMBER));
                return waiting;
            });

            assertThat(locking.get(20, TimeUnit.SECONDS)).isTrue();
        } finally {
            pool.shutdownNow();
        }
        assertThat(accounts.status(userId)).isEqualTo("LOCKED");
        assertThat(accounts.usableSessions(userId)).isZero();
    }

    private String login(UUID user) {
        return authService.login(new LoginRequest(TestAccounts.emailOf(user), TestAccounts.PASSWORD), "203.0.113.40")
                .refreshToken();
    }

    private static void letItReachTheLock(Future<?> work) {
        try {
            work.get(1500, TimeUnit.MILLISECONDS);
        } catch (TimeoutException expected) {
            // Đang chờ khóa, đúng như cần.
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}

package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Kiểm tra ràng buộc của V1__auth.sql trên MySQL thật. Mỗi ca tự hoàn tác. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuthSchemaIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void blocksTwoActiveAccountsWithSameEmail() {
        String email = uniqueEmail();
        insertUser(email, "ACTIVE", null);

        assertThatThrownBy(() -> insertUser(email, "ACTIVE", null))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("uk_users_email_active");
    }

    @Test
    void allowsReusingEmailAfterSoftDelete() {
        String email = uniqueEmail();
        String deletedId = insertUser(email, "ACTIVE", null);
        jdbc.update("UPDATE users SET deleted_at = UTC_TIMESTAMP() WHERE id = ?", deletedId);

        insertUser(email, "ACTIVE", null);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email))
                .isEqualTo(2);
    }

    @Test
    void rejectsLockedAccountWithoutReason() {
        assertThatThrownBy(() -> insertUser(uniqueEmail(), "LOCKED", null))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ck_users_lock_reason");
    }

    @Test
    void rejectsUnknownAccountStatus() {
        assertThatThrownBy(() -> insertUser(uniqueEmail(), "DELETED", null))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ck_users_status");
    }

    @Test
    void blocksAssigningSameRoleTwice() {
        String userId = insertUser(uniqueEmail(), "ACTIVE", null);
        insertMemberRole(userId);

        assertThatThrownBy(() -> insertMemberRole(userId))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("uk_user_role_active");
    }

    @Test
    void seedsTwoRolesAndSixConfigKeys() {
        assertThat(jdbc.queryForList("SELECT code FROM role", String.class))
                .containsExactlyInAnyOrder("MEMBER", "SYSTEM_ADMIN");
        assertThat(jdbc.queryForList("SELECT config_key FROM system_config", String.class))
                .containsExactlyInAnyOrder("app.name", "upload.max_image_mb", "upload.allowed_image_types",
                        "membership.approval_mode", "auth.access_token_minutes", "auth.refresh_token_days");
    }

    private String insertUser(String email, String status, String lockReason) {
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,
                                   status, lock_reason, created_at, updated_at)
                VALUES (?, ?, 'khong-phai-bam-that', 'Nguyễn Văn Thử', 'nguyen van thu', '1990-01-01',
                        ?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())
                """, id, email, status, lockReason);
        return id;
    }

    private void insertMemberRole(String userId) {
        jdbc.update("""
                INSERT INTO user_role (id, user_id, role_id, created_at, updated_at)
                SELECT ?, ?, id, UTC_TIMESTAMP(), UTC_TIMESTAMP() FROM role WHERE code = 'MEMBER'
                """, UUID.randomUUID().toString(), userId);
    }

    private static String uniqueEmail() {
        return "schema-" + UUID.randomUUID() + "@example.com";
    }
}

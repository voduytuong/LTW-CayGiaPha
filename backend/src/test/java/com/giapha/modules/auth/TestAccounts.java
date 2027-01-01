package com.giapha.modules.auth;

import com.giapha.common.util.TextNormalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Tạo tài khoản, dòng họ, chi cho các ca không bọc giao dịch của kiểm thử. Gọi {@link #deleteAll()} ở
 * {@code @AfterEach}: chỉ xóa những gì lớp này đã tạo.
 */
final class TestAccounts {

    static final String PASSWORD = "MatKhauThu#2026";
    /** Chi phí băm thấp nhất, để tạo nhiều tài khoản mà kiểm thử vẫn nhanh. */
    private static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

    private final JdbcTemplate jdbc;
    private final List<UUID> users = new ArrayList<>();
    private final List<UUID> families = new ArrayList<>();

    TestAccounts(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Tài khoản đang hoạt động, vai trò MEMBER, mật khẩu {@link #PASSWORD}. */
    UUID user(String fullName) {
        return user(fullName, "MEMBER");
    }

    UUID admin(String fullName) {
        return user(fullName, "MEMBER", "SYSTEM_ADMIN");
    }

    private UUID user(String fullName, String... roles) {
        UUID id = UUID.randomUUID();
        users.add(id);
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, phone, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, ?, ?, ?, '0900000001', '1995-08-20',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), emailOf(id), PASSWORD_HASH, fullName,
                TextNormalizer.toSearchName(fullName));
        for (String role : roles) {
            jdbc.update("INSERT INTO user_role (id, user_id, role_id, created_at, updated_at)"
                            + " SELECT UUID(), ?, id, UTC_TIMESTAMP(), UTC_TIMESTAMP() FROM role WHERE code = ?",
                    id.toString(), role);
        }
        return id;
    }

    static String emailOf(UUID userId) {
        return userId + "@account-test.example.com";
    }

    UUID family(String name) {
        UUID id = UUID.randomUUID();
        families.add(id);
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString(), name);
        return id;
    }

    UUID branch(UUID familyId, String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO branch (id, family_id, name, created_at, updated_at)"
                + " VALUES (?, ?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString(), familyId.toString(), name);
        return id;
    }

    /** branchId null và role BRANCH_ADMIN là Trưởng họ. */
    void membership(UUID userId, UUID familyId, UUID branchId, String role, String status) {
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, branch_id, role, status, reject_reason,"
                        + " created_at, updated_at) VALUES (UUID(), ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                userId.toString(), familyId.toString(), branchId == null ? null : branchId.toString(), role, status,
                "REJECTED".equals(status) ? "Sai thông tin" : null);
    }

    String status(UUID userId) {
        return jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, userId.toString());
    }

    String lockReason(UUID userId) {
        return jdbc.queryForObject("SELECT lock_reason FROM users WHERE id = ?", String.class, userId.toString());
    }

    List<String> roles(UUID userId) {
        return jdbc.queryForList("SELECT r.code FROM user_role ur JOIN role r ON r.id = ur.role_id"
                + " WHERE ur.user_id = ? AND ur.deleted_at IS NULL ORDER BY r.code", String.class, userId.toString());
    }

    int usableSessions(UUID userId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, userId.toString());
    }

    /** Mã hành động trong nhật ký về tài khoản này, xếp theo bảng chữ cái. */
    List<String> auditActions(UUID userId) {
        return jdbc.queryForList("SELECT action FROM audit_log WHERE target_id = ? ORDER BY action", String.class,
                userId.toString());
    }

    void deleteAll() {
        for (UUID user : users) {
            String id = user.toString();
            jdbc.update("DELETE FROM audit_log WHERE target_id = ? OR actor_user_id = ? OR detail ->> '$.email' = ?",
                    id, id, emailOf(user));
            for (String table : List.of("password_reset_code", "refresh_token", "user_role", "member_verification")) {
                jdbc.update("DELETE FROM " + table + " WHERE user_id = ?", id);
            }
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        }
        for (UUID family : families) {
            jdbc.update("DELETE FROM audit_log WHERE family_id = ?", family.toString());
            jdbc.update("DELETE FROM branch WHERE family_id = ?", family.toString());
            jdbc.update("DELETE FROM family WHERE id = ?", family.toString());
        }
        users.clear();
        families.clear();
    }
}

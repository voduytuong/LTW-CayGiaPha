package com.giapha.modules.auth.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Mã đặt lại mật khẩu dùng một lần. Chỉ lưu băm BCrypt; hủy mã là xóa mềm. */
@Entity
@Table(name = "password_reset_code")
public class PasswordResetCode extends BaseEntity {

    private static final int MAX_FAILED_ATTEMPTS = 5;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "code_hash", nullable = false, updatable = false, length = 100)
    private String codeHash;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "used_at")
    private Instant usedAt;

    protected PasswordResetCode() {
    }

    public PasswordResetCode(UUID userId, String codeHash, Instant expiresAt) {
        this.userId = userId;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
    }

    public boolean isUsable(Instant now) {
        return usedAt == null && !isDeleted() && now.isBefore(expiresAt);
    }

    public void markUsed(Instant now) {
        this.usedAt = now;
    }

    /** Nhập sai lần thứ 5 thì mã bị hủy (FR-07). */
    public void recordFailure() {
        failedAttempts++;
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            softDelete();
        }
    }

    public String getCodeHash() {
        return codeHash;
    }

    /** Không in giá trị băm ra log. */
    @Override
    public String toString() {
        return "PasswordResetCode[id=" + id + ", userId=" + userId + ", expiresAt=" + expiresAt + "]";
    }
}

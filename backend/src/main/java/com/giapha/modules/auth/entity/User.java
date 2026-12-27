package com.giapha.modules.auth.entity;

import com.giapha.common.audit.BaseEntity;
import com.giapha.common.util.TextNormalizer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/** Tài khoản. Email luôn ở dạng đã chuẩn hóa; mật khẩu chỉ lưu băm BCrypt. */
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "search_name", nullable = false, length = 150)
    private String searchName;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(name = "lock_reason")
    private String lockReason;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    protected User() {
    }

    public User(String email, String passwordHash, String fullName, String phone, LocalDate dateOfBirth) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.searchName = TextNormalizer.toSearchName(fullName);
        this.phone = phone;
        this.dateOfBirth = dateOfBirth;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public void lock(String reason) {
        this.status = UserStatus.LOCKED;
        this.lockReason = reason;
    }

    public void recordLogin(Instant at) {
        this.lastLoginAt = at;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public UserStatus getStatus() {
        return status;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    /** Không in email và băm mật khẩu ra log. */
    @Override
    public String toString() {
        return "User[id=" + id + ", status=" + status + "]";
    }
}

package com.giapha.modules.auth.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;

/** Tư cách thành viên và yêu cầu gia nhập dòng họ. */
@Entity
@Table(name = "member_verification")
public class MemberVerification extends BaseEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "branch_id")
    private UUID branchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private MemberRole role;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "reject_reason")
    private String rejectReason;

    @Column(name = "message", updatable = false)
    private String message;

    protected MemberVerification() {
    }

    public static MemberVerification joinRequest(UUID userId, UUID familyId, UUID branchId, String message) {
        MemberVerification m = new MemberVerification();
        m.userId = userId;
        m.familyId = familyId;
        m.branchId = branchId;
        m.message = message;
        m.role = MemberRole.MEMBER;
        m.status = "PENDING";
        return m;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getMessage() {
        return message;
    }

    public static MemberVerification familyHead(UUID userId, UUID familyId) {
        MemberVerification m = new MemberVerification();
        m.userId = userId;
        m.familyId = familyId;
        m.role = MemberRole.BRANCH_ADMIN;
        m.status = "APPROVED";
        return m;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public UUID getBranchId() {
        return branchId;
    }

    public MemberRole getRole() {
        return role;
    }

    public String getStatus() {
        return status;
    }

    public String getRejectReason() {
        return rejectReason;
    }
}

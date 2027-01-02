package com.giapha.modules.auth.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Tư cách thành viên và yêu cầu gia nhập dòng họ. */
@Entity
@Table(name = "member_verification")
public class MemberVerification extends BaseEntity {

    private static final String APPROVED = "APPROVED";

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

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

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
        m.status = APPROVED;
        return m;
    }

    /** Quản trị viên gán thẳng vào dòng họ, không qua yêu cầu gia nhập (FR-84). */
    public static MemberVerification assigned(UUID userId, UUID familyId, UUID branchId, MemberRole role,
                                              UUID reviewer, Instant now) {
        MemberVerification m = new MemberVerification();
        m.userId = userId;
        m.familyId = familyId;
        m.approve(branchId, role, reviewer, now);
        return m;
    }

    /** Duyệt yêu cầu đang chờ, hoặc đổi chi và vai trò của người đã được duyệt. */
    public void approve(UUID branchId, MemberRole role, UUID reviewer, Instant now) {
        this.branchId = branchId;
        this.role = role;
        this.status = APPROVED;
        this.reviewedBy = reviewer;
        this.reviewedAt = now;
    }

    /** Thôi làm Trưởng họ, vẫn ở trong dòng họ (SRS-17). */
    public void reject(String reason, UUID reviewer, Instant now) {
        this.status = "REJECTED";
        this.rejectReason = reason;
        this.reviewedBy = reviewer;
        this.reviewedAt = now;
    }

    public void stepDown() {
        this.role = MemberRole.MEMBER;
    }

    /** Kết thúc vì chuyển sang dòng họ khác: yêu cầu đang chờ thì hủy, đã được duyệt thì rời dòng họ. */
    public void leave() {
        this.status = APPROVED.equals(status) ? "REMOVED" : "CANCELLED";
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

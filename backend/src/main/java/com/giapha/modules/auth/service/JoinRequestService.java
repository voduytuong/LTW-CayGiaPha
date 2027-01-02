package com.giapha.modules.auth.service;

import java.util.Map;
import java.util.List;
import org.springframework.transaction.annotation.Isolation;
import com.giapha.modules.community.api.NotificationType;
import com.giapha.modules.community.api.NotificationCommand;
import com.giapha.modules.auth.entity.MemberRole;
import com.giapha.modules.auth.api.MembershipCommand;
import com.giapha.modules.auth.api.ConfigQuery;
import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.modules.auth.dto.JoinRequestCreateRequest;
import com.giapha.modules.auth.dto.JoinRequestResponse;
import com.giapha.modules.auth.entity.MemberVerification;
import com.giapha.modules.auth.repository.MemberVerificationRepository;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.api.FamilyQuery;
import com.giapha.common.web.PageResponse;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.auth.dto.JoinRequestSummaryResponse;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Yêu cầu gia nhập dòng họ (FR-10, FR-12). */
@Service
public class JoinRequestService {

    private final MemberVerificationRepository repository;
    private final FamilyQuery families;
    private final BranchQuery branches;
    private final AuditLogger auditLogger;
    private final Clock clock;
    private final MembershipQuery memberships;
    private final UserRepository users;
    private final MembershipCommand commands;
    private final ConfigQuery config;
    private final NotificationCommand notifications;

    public JoinRequestService(MemberVerificationRepository repository, FamilyQuery families,
                              BranchQuery branches, AuditLogger auditLogger, Clock clock,
                              MembershipQuery memberships, UserRepository users,
                              MembershipCommand commands, ConfigQuery config,
                              NotificationCommand notifications) {
        this.repository = repository;
        this.families = families;
        this.branches = branches;
        this.auditLogger = auditLogger;
        this.clock = clock;
        this.memberships = memberships;
        this.users = users;
        this.commands = commands;
        this.config = config;
        this.notifications = notifications;
    }

    /** Mã là mã dòng họ hoặc mã chi. Quản trị viên không được gia nhập (SRS-14). */
    @Transactional
    public JoinRequestResponse create(JoinRequestCreateRequest request) {
        AuthenticatedUser user = CurrentUser.require();
        if (user.isSystemAdmin()) {
            throw new ApiException(ErrorCode.PERM_001, "Quản trị viên không được xin gia nhập dòng họ");
        }
        var branch = branches.findBranch(request.joinCode());
        UUID familyId = branch.map(BranchQuery.BranchView::familyId).orElse(request.joinCode());
        if (families.findFamily(familyId).isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND_001, "Không tìm thấy dòng họ hoặc chi có mã này");
        }
        if (repository.existsActiveByUserId(user.userId())) {
            throw alreadyActive();
        }
        String message = request.message() == null || request.message().isBlank()
                ? null : request.message().trim();
        MemberVerification saved;
        try {
            saved = repository.saveAndFlush(MemberVerification.joinRequest(user.userId(), familyId,
                    branch.map(BranchQuery.BranchView::id).orElse(null), message));
        } catch (DataIntegrityViolationException e) {
            // Hai yêu cầu cùng lúc: UNIQUE active_user_id chặn yêu cầu đến sau.
            throw alreadyActive();
        }
        auditLogger.log(AuditAction.JOIN_REQUESTED, "member_verification", saved.getId(), familyId, null);
        notifyManagers(saved);
        return toResponse(saved);
    }

    /** Người gửi hủy yêu cầu của chính mình khi còn chờ duyệt (FR-10). */
    @Transactional
    public JoinRequestResponse cancel(UUID requestId) {
        UUID userId = CurrentUser.require().userId();
        MemberVerification record = find(requestId);
        if (!record.getUserId().equals(userId)) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        if (repository.cancelPending(requestId, Instant.now(clock)) == 0) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Yêu cầu không còn ở trạng thái chờ duyệt");
        }
        MemberVerification cancelled = find(requestId);
        auditLogger.log(AuditAction.JOIN_CANCELLED, "member_verification", requestId,
                cancelled.getFamilyId(), null);
        return toResponse(cancelled);
    }

    /** Trưởng họ thấy cả dòng họ; Trưởng chi chỉ thấy yêu cầu vào chi mình và chi con (FR-11). */
    @Transactional(readOnly = true)
    public PageResponse<JoinRequestSummaryResponse> list(String status, int page, int size) {
        MembershipView me = memberships.getMembership(CurrentUser.require().userId());
        if (me == null || !"BRANCH_ADMIN".equals(me.role())) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Page<MemberVerification> found = me.isFamilyHead()
                ? repository.findRequests(me.familyId(), status, pageable)
                : repository.findBranchRequests(me.familyId(), status,
                        branches.getSubtreeIds(me.branchId()), pageable);
        return PageResponse.of(found.map(this::toSummary));
    }

    private JoinRequestSummaryResponse toSummary(MemberVerification m) {
        User u = users.findById(m.getUserId()).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        JoinRequestResponse r = toResponse(m);
        return new JoinRequestSummaryResponse(r.id(), r.userId(), r.familyId(), r.familyName(), r.branchId(),
                r.branchName(), r.role(), r.status(), r.message(), r.rejectReason(), r.createdAt(),
                new JoinRequestSummaryResponse.Applicant(u.getFullName(), u.getEmail(), u.getDateOfBirth()));
    }

    /** Duyệt: người thứ hai bấm cùng lúc chờ khóa rồi thấy yêu cầu đã xử lý và nhận 409 (FR-13). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public JoinRequestResponse approve(UUID requestId) {
        UUID userId = repository.findUserIdOf(requestId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        UUID familyId = repository.findFamilyIdOf(requestId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        // Khóa theo đúng thứ tự của assign (tài khoản, dòng họ) để không khóa chéo nhau.
        users.findActiveByIdForUpdate(userId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        families.lockFamily(familyId);
        MemberVerification pending = lockPending(requestId);
        commands.assign(userId, familyId, pending.getBranchId(), MemberRole.MEMBER);
        auditLogger.log(AuditAction.JOIN_APPROVED, "member_verification", requestId, familyId, null);
        notifications.create(familyId, userId, NotificationType.JOIN_REQUEST_APPROVED,
                "Yêu cầu gia nhập đã được duyệt", null, Map.of("requestId", requestId.toString()));
        return toResponse(find(requestId));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public JoinRequestResponse reject(UUID requestId, String reason) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 255) {
            throw new ApiException(ErrorCode.VALID_001, "Nhập lý do từ chối, tối đa 255 ký tự");
        }
        MemberVerification pending = lockPending(requestId);
        pending.reject(reason.trim(), CurrentUser.require().userId(), Instant.now(clock));
        repository.saveAndFlush(pending);
        auditLogger.log(AuditAction.JOIN_REJECTED, "member_verification", requestId, pending.getFamilyId(), null);
        notifications.create(pending.getFamilyId(), pending.getUserId(), NotificationType.JOIN_REQUEST_REJECTED,
                "Yêu cầu gia nhập bị từ chối", reason.trim(), Map.of("requestId", requestId.toString()));
        return toResponse(pending);
    }

    /** Khóa yêu cầu, kiểm quyền người duyệt rồi mới kiểm trạng thái, để người ngoài không dò được. */
    private MemberVerification lockPending(UUID requestId) {
        MemberVerification record = repository.lockById(requestId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        MembershipView me = memberships.getMembership(CurrentUser.require().userId());
        boolean allowed = me != null && "BRANCH_ADMIN".equals(me.role())
                && me.familyId().equals(record.getFamilyId())
                && (me.isFamilyHead() || (!"FAMILY_HEAD_ONLY".equals(config.getString("membership.approval_mode"))
                        && record.getBranchId() != null
                        && branches.getSubtreeIds(me.branchId()).contains(record.getBranchId())));
        if (!allowed) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        if (!"PENDING".equals(record.getStatus())) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Yêu cầu đã được xử lý");
        }
        return record;
    }

    private void notifyManagers(MemberVerification request) {
        List<UUID> recipients = repository.findManagers(request.getFamilyId()).stream()
                .filter(m -> m.getBranchId() == null || (request.getBranchId() != null
                        && branches.getSubtreeIds(m.getBranchId()).contains(request.getBranchId())))
                .map(MemberVerification::getUserId)
                .toList();
        notifications.createBulk(request.getFamilyId(), recipients, NotificationType.JOIN_REQUEST_CREATED,
                "Có yêu cầu gia nhập mới", null, Map.of("requestId", request.getId().toString()));
    }

    private MemberVerification find(UUID requestId) {
        return repository.findById(requestId)
                .filter(m -> !m.isDeleted())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private static ApiException alreadyActive() {
        return new ApiException(ErrorCode.CONFLICT_001, "Bạn đã thuộc một dòng họ hoặc đang có yêu cầu chờ duyệt");
    }

    private JoinRequestResponse toResponse(MemberVerification m) {
        String familyName = families.findFamily(m.getFamilyId()).map(FamilyQuery.FamilyView::name).orElse(null);
        String branchName = m.getBranchId() == null ? null
                : branches.findBranch(m.getBranchId()).map(BranchQuery.BranchView::name).orElse(null);
        return new JoinRequestResponse(m.getId(), m.getUserId(), m.getFamilyId(), familyName, m.getBranchId(),
                branchName, m.getRole().name(), m.getStatus(), m.getMessage(), m.getRejectReason(),
                m.getCreatedAt());
    }
}

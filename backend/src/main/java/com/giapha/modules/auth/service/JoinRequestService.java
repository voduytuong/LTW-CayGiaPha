package com.giapha.modules.auth.service;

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

    public JoinRequestService(MemberVerificationRepository repository, FamilyQuery families,
                              BranchQuery branches, AuditLogger auditLogger, Clock clock,
                              MembershipQuery memberships, UserRepository users) {
        this.repository = repository;
        this.families = families;
        this.branches = branches;
        this.auditLogger = auditLogger;
        this.clock = clock;
        this.memberships = memberships;
        this.users = users;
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

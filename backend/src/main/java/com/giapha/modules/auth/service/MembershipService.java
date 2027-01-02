package com.giapha.modules.auth.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.modules.auth.api.MembershipCommand;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.auth.entity.MemberRole;
import com.giapha.modules.auth.entity.MemberVerification;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.repository.MemberVerificationRepository;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRoleRepository;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.api.FamilyQuery;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Tư cách thành viên dòng họ. Module khác đọc qua {@link MembershipQuery}. */
@Service
public class MembershipService implements MembershipQuery, MembershipCommand {

    private final MemberVerificationRepository repository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final FamilyQuery families;
    private final BranchQuery branches;
    private final AuditLogger auditLogger;
    private final Clock clock;

    /** Lazy: Service hiện thực FamilyQuery, BranchQuery cũng cần MembershipQuery, tạo ngay sẽ thành vòng phụ thuộc. */
    public MembershipService(MemberVerificationRepository repository, UserRepository userRepository,
                             UserRoleRepository userRoleRepository, @Lazy FamilyQuery families,
                             @Lazy BranchQuery branches, AuditLogger auditLogger, Clock clock) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.families = families;
        this.branches = branches;
        this.auditLogger = auditLogger;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public MembershipView getMembership(UUID userId) {
        return repository.findApprovedByUserId(userId)
                .map(m -> new MembershipView(m.getFamilyId(), m.getBranchId(), m.getRole().name()))
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasActiveMembership(UUID userId) {
        return repository.existsActiveByUserId(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasActiveBranchMembers(UUID branchId) {
        return repository.existsActiveByBranchId(branchId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasActiveMembers(UUID familyId) {
        return repository.existsActiveByFamilyId(familyId);
    }

    @Override
    @Transactional
    public void addFamilyHead(UUID userId, UUID familyId) {
        repository.saveAndFlush(MemberVerification.familyHead(userId, familyId));
    }

    /** Giữ tài khoản, rồi dòng họ, rồi mới đọc tư cách: hai người cùng đổi Trưởng họ thì chạy lần lượt. */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void assign(UUID userId, UUID familyId, UUID branchId, MemberRole role) {
        if (userRepository.findActiveByIdForUpdate(userId).isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND_001, "Không tìm thấy tài khoản");
        }
        if (userRoleRepository.findRoleNamesByUserId(userId).contains(RoleName.SYSTEM_ADMIN)) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Quản trị viên hệ thống không thuộc dòng họ nào");
        }
        families.lockFamily(familyId);
        requireBranchOf(familyId, branchId);

        if (role == MemberRole.BRANCH_ADMIN && branchId == null) {
            repository.findFamilyHeadsForUpdate(familyId).stream()
                    .filter(head -> !head.getUserId().equals(userId))
                    .forEach(this::replaceHead);
        }

        UUID reviewer = CurrentUser.find().map(AuthenticatedUser::userId).orElse(null);
        MemberVerification current = repository.findActiveForUpdate(userId).orElse(null);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("role", role.name());
        detail.put("branchId", branchId);
        if (current != null) {
            detail.put("previousFamilyId", current.getFamilyId());
            detail.put("previousBranchId", current.getBranchId());
            detail.put("previousRole", current.getRole().name());
            detail.put("previousStatus", current.getStatus());
        }
        if (current != null && current.getFamilyId().equals(familyId)) {
            current.approve(branchId, role, reviewer, clock.instant());
        } else {
            if (current != null) {
                current.leave();
                // Ghi xuống trước khi thêm dòng mới, vì mỗi tài khoản chỉ có một tư cách đang hiệu lực (UNIQUE).
                repository.saveAndFlush(current);
            }
            repository.save(MemberVerification.assigned(userId, familyId, branchId, role, reviewer, clock.instant()));
        }
        auditLogger.log(AuditAction.MEMBERSHIP_ASSIGNED, "USER", userId, familyId, detail);
    }

    private void replaceHead(MemberVerification head) {
        head.stepDown();
        auditLogger.log(AuditAction.ROLE_CHANGED, "USER", head.getUserId(), head.getFamilyId(),
                Map.of("role", MemberRole.MEMBER.name(), "reason", "NEW_FAMILY_HEAD"));
    }

    private void requireBranchOf(UUID familyId, UUID branchId) {
        if (branchId != null && branches.findBranch(branchId)
                .filter(branch -> branch.familyId().equals(familyId)).isEmpty()) {
            throw ApiException.invalidField("branchId", "Chi không thuộc dòng họ đã chọn");
        }
    }
}

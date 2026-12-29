package com.giapha.modules.genealogy.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipCommand;
import com.giapha.modules.genealogy.api.FamilyQuery;
import com.giapha.modules.genealogy.dto.FamilyRequest;
import com.giapha.modules.genealogy.dto.FamilyResponse;
import com.giapha.modules.genealogy.dto.FamilyUpdateRequest;
import com.giapha.modules.genealogy.entity.Family;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dòng họ (FR-16, FR-17). Module khác đọc qua {@link FamilyQuery}. */
@Service
public class FamilyService implements FamilyQuery {

    private final FamilyRepository familyRepository;
    private final MembershipCommand memberships;
    private final PermissionGuard guard;
    private final AuditLogger auditLogger;

    public FamilyService(FamilyRepository familyRepository, MembershipCommand memberships,
                         PermissionGuard guard, AuditLogger auditLogger) {
        this.familyRepository = familyRepository;
        this.memberships = memberships;
        this.guard = guard;
        this.auditLogger = auditLogger;
    }

    /** Tạo dòng họ, người tạo thành Trưởng họ trong cùng giao dịch (FR-16). */
    @Transactional
    public FamilyResponse create(FamilyRequest request) {
        AuthenticatedUser user = CurrentUser.require();
        // Quản trị viên không thuộc dòng họ nào (SRS-18).
        if (user.isSystemAdmin() || memberships.hasActiveMembership(user.userId())) {
            throw new ApiException(ErrorCode.CONFLICT_001);
        }
        Family family = familyRepository.saveAndFlush(
                new Family(request.name().trim(), request.description()));
        try {
            memberships.addFamilyHead(user.userId(), family.getId());
        } catch (DataIntegrityViolationException e) {
            // Hai yêu cầu cùng lúc: UNIQUE active_user_id chặn yêu cầu đến sau.
            throw new ApiException(ErrorCode.CONFLICT_001);
        }
        auditLogger.log(AuditAction.ROLE_CHANGED, "family", family.getId(), family.getId(),
                Map.of("role", "FAMILY_HEAD"));
        return FamilyResponse.of(family);
    }

    @Transactional(readOnly = true)
    public FamilyResponse get(UUID familyId) {
        guard.requireMember(familyId);
        return FamilyResponse.of(find(familyId));
    }

    /** Trường bỏ trống (null) giữ nguyên; mô tả rỗng thì xóa mô tả (FR-17). */
    @Transactional
    public FamilyResponse update(UUID familyId, FamilyUpdateRequest request) {
        guard.requireFamilyAdmin(familyId);
        Family family = find(familyId);
        if (request.name() != null) {
            family.rename(request.name().trim());
        }
        if (request.description() != null) {
            family.describe(request.description().isBlank() ? null : request.description());
        }
        return FamilyResponse.of(familyRepository.saveAndFlush(family));
    }

    /** Chỉ Quản trị viên, và chỉ khi dòng họ không còn thành viên (FR-17). */
    @Transactional
    public void delete(UUID familyId) {
        guard.requireSystemAdmin();
        Family family = find(familyId);
        if (memberships.hasActiveMembers(familyId)) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Dòng họ vẫn còn thành viên");
        }
        family.softDelete();
    }

    @Override
    @Transactional(readOnly = true)
    public FamilyView getFamily(UUID familyId) {
        Family family = find(familyId);
        return new FamilyView(family.getId(), family.getName(), family.getDescription());
    }

    private Family find(UUID familyId) {
        return familyRepository.findByIdAndDeletedAtIsNull(familyId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }
}

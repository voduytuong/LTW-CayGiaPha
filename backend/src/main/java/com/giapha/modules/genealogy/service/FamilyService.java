package com.giapha.modules.genealogy.service;

import java.util.Optional;
import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipCommand;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.genealogy.api.FamilyQuery;
import com.giapha.modules.genealogy.dto.FamilyRequest;
import com.giapha.modules.genealogy.dto.FamilyResponse;
import com.giapha.modules.genealogy.dto.FamilyUpdateRequest;
import com.giapha.modules.genealogy.entity.Family;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dòng họ (FR-16, FR-17). Module khác đọc qua {@link FamilyQuery}. */
@Service
public class FamilyService implements FamilyQuery {

    private final FamilyRepository familyRepository;
    private final MembershipQuery memberships;
    private final MembershipCommand membershipCommand;
    private final PermissionGuard guard;
    private final AuditLogger auditLogger;

    public FamilyService(FamilyRepository familyRepository, MembershipQuery memberships,
                         MembershipCommand membershipCommand, PermissionGuard guard, AuditLogger auditLogger) {
        this.familyRepository = familyRepository;
        this.memberships = memberships;
        this.membershipCommand = membershipCommand;
        this.guard = guard;
        this.auditLogger = auditLogger;
    }

    /**
     * Tạo dòng họ, người tạo thành Trưởng họ trong cùng giao dịch (FR-16).
     * Quản trị viên tạo được nhưng không thuộc dòng họ nào (SRS-18).
     */
    @Transactional
    public FamilyResponse create(FamilyRequest request) {
        AuthenticatedUser user = CurrentUser.require();
        if (!user.isSystemAdmin() && memberships.hasActiveMembership(user.userId())) {
            throw alreadyInFamily();
        }
        Family family = familyRepository.saveAndFlush(
                new Family(request.name().trim(), blankToNull(request.description())));
        if (!user.isSystemAdmin()) {
            try {
                membershipCommand.addFamilyHead(user.userId(), family.getId());
            } catch (DataIntegrityViolationException e) {
                // Hai yêu cầu cùng lúc: UNIQUE active_user_id chặn yêu cầu đến sau.
                throw alreadyInFamily();
            }
        }
        audit(AuditAction.FAMILY_CREATED, family.getId());
        return FamilyResponse.of(family);
    }

    @Transactional(readOnly = true)
    public FamilyResponse get(UUID familyId) {
        Family family = find(familyId);
        guard.requireMember(familyId);
        return FamilyResponse.of(family);
    }

    /** Trường bỏ trống (null) giữ nguyên; mô tả rỗng thì xóa mô tả (FR-17). */
    @Transactional
    public FamilyResponse update(UUID familyId, FamilyUpdateRequest request) {
        Family family = find(familyId);
        guard.requireFamilyAdmin(familyId);
        if (request.name() != null) {
            family.rename(request.name().trim());
        }
        if (request.description() != null) {
            family.describe(blankToNull(request.description()));
        }
        Family saved = familyRepository.saveAndFlush(family);
        audit(AuditAction.FAMILY_UPDATED, familyId);
        return FamilyResponse.of(saved);
    }

    /** Chỉ Quản trị viên, và chỉ khi dòng họ không còn thành viên, tính cả người trên cây (FR-17). */
    @Transactional
    public void delete(UUID familyId) {
        guard.requireSystemAdmin();
        Family family = find(familyId);
        if (memberships.hasActiveMembers(familyId) || familyRepository.countPersons(familyId) > 0) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Dòng họ vẫn còn thành viên");
        }
        family.softDelete();
        audit(AuditAction.FAMILY_DELETED, familyId);
    }

    @Override
    @Transactional(readOnly = true)
    public FamilyView getFamily(UUID familyId) {
        Family family = find(familyId);
        return new FamilyView(family.getId(), family.getName(), family.getDescription());
    }

    private void audit(AuditAction action, UUID familyId) {
        auditLogger.log(action, "FAMILY", familyId, familyId, null);
    }

    private static ApiException alreadyInFamily() {
        return new ApiException(ErrorCode.CONFLICT_001, "Bạn đã thuộc hoặc đang chờ duyệt vào một dòng họ");
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text;
    }

    /** Gọi trước khi kiểm tra quyền: không tồn tại trả 404, thuộc dòng họ khác trả 403 (SRS-06). */
    private Family find(UUID familyId) {
        return familyRepository.findByIdAndDeletedAtIsNull(familyId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FamilyView> findFamily(UUID id) {
        return familyRepository.findByIdAndDeletedAtIsNull(id)
                .map(f -> new FamilyView(f.getId(), f.getName(), f.getDescription()));
    }
}

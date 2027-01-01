package com.giapha.modules.genealogy.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.dto.BranchRequest;
import com.giapha.modules.genealogy.dto.BranchResponse;
import com.giapha.modules.genealogy.dto.BranchUpdateRequest;
import com.giapha.modules.genealogy.entity.Branch;
import com.giapha.modules.genealogy.repository.BranchRepository;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Chi họ (FR-18). Module khác đọc qua {@link BranchQuery}. */
@Service
public class BranchService implements BranchQuery {

    private final BranchRepository branchRepository;
    private final FamilyRepository familyRepository;
    private final MembershipQuery memberships;
    private final PermissionGuard guard;
    private final AuditLogger auditLogger;

    public BranchService(BranchRepository branchRepository, FamilyRepository familyRepository,
                         MembershipQuery memberships, PermissionGuard guard, AuditLogger auditLogger) {
        this.branchRepository = branchRepository;
        this.familyRepository = familyRepository;
        this.memberships = memberships;
        this.guard = guard;
        this.auditLogger = auditLogger;
    }

    @Transactional(readOnly = true)
    public List<BranchResponse> list(UUID familyId) {
        requireFamily(familyId);
        guard.requireMember(familyId);
        return branchRepository.findByFamilyIdAndDeletedAtIsNull(familyId).stream()
                .sorted(Comparator.comparing(Branch::getCreatedAt).thenComparing(Branch::getName))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public BranchResponse get(UUID branchId) {
        Branch branch = find(branchId);
        guard.requireMember(branch.getFamilyId());
        return toResponse(branch);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BranchResponse create(UUID familyId, BranchRequest request) {
        lockFamily(familyId);
        guard.requireManager(familyId, request.parentBranchId());
        requireParent(familyId, request.parentBranchId());
        requirePerson(familyId, request.originPersonId());
        requirePerson(familyId, request.headPersonId());
        Branch branch = branchRepository.saveAndFlush(new Branch(familyId, request.name().trim(),
                request.parentBranchId(), request.originPersonId(), request.headPersonId(),
                blankToNull(request.description())));
        audit(AuditAction.BRANCH_CREATED, branch);
        return toResponse(branch);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BranchResponse update(UUID branchId, BranchUpdateRequest request) {
        Branch branch = lockAndFind(branchId);
        UUID familyId = branch.getFamilyId();
        guard.requireManager(familyId, branchId);
        UUID parentId = request.getParentBranchId();
        // Biểu mẫu có thể gửi lại chi cha đang có; chỉ kiểm quyền với chi cha khi thật sự đổi.
        if (request.isParentBranchIdSet() && !Objects.equals(parentId, branch.getParentBranchId())) {
            guard.requireManager(familyId, parentId);
            requireParent(familyId, parentId);
            if (parentId != null && getSubtreeIds(branchId).contains(parentId)) {
                throw new ApiException(ErrorCode.CONFLICT_001, "Chi cha không được là chính chi này hoặc chi con");
            }
            branch.moveTo(parentId);
        }
        if (request.getName() != null) {
            branch.rename(request.getName().trim());
        }
        if (request.isHeadPersonIdSet()) {
            requirePerson(familyId, request.getHeadPersonId());
            branch.assignHead(request.getHeadPersonId());
        }
        if (request.isDescriptionSet()) {
            branch.describe(blankToNull(request.getDescription()));
        }
        Branch saved = branchRepository.saveAndFlush(branch);
        audit(AuditAction.BRANCH_UPDATED, saved);
        return toResponse(saved);
    }

    /** Không xóa chi còn chi con, người trên cây hoặc tài khoản (FR-18). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(UUID branchId) {
        Branch branch = lockAndFind(branchId);
        guard.requireManager(branch.getFamilyId(), branchId);
        if (getSubtreeIds(branchId).size() > 1
                || branchRepository.countPersons(branchId) > 0
                || memberships.hasActiveBranchMembers(branchId)) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Chi họ còn thành viên hoặc chi con");
        }
        branch.softDelete();
        audit(AuditAction.BRANCH_DELETED, branch);
    }

    @Override
    @Transactional(readOnly = true)
    public BranchView getBranch(UUID branchId) {
        Branch b = find(branchId);
        return new BranchView(b.getId(), b.getFamilyId(), b.getName(), b.getParentBranchId(),
                b.getOriginPersonId(), b.getHeadPersonId());
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> getSubtreeIds(UUID branchId) {
        List<Branch> all = branchRepository.findByFamilyIdAndDeletedAtIsNull(find(branchId).getFamilyId());
        Set<UUID> result = new LinkedHashSet<>();
        Deque<UUID> queue = new ArrayDeque<>();
        queue.add(branchId);
        while (!queue.isEmpty()) {
            UUID current = queue.remove();
            // Bỏ qua mã đã gặp để dữ liệu lỗi tạo vòng không làm lặp vô hạn.
            if (result.add(current)) {
                all.stream()
                        .filter(b -> current.equals(b.getParentBranchId()))
                        .forEach(b -> queue.add(b.getId()));
            }
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> getNames(Collection<UUID> branchIds) {
        return branchRepository.findByIdInAndDeletedAtIsNull(Set.copyOf(branchIds)).stream()
                .collect(Collectors.toMap(Branch::getId, Branch::getName));
    }

    private BranchResponse toResponse(Branch b) {
        UUID origin = b.getOriginPersonId();
        UUID head = b.getHeadPersonId();
        return new BranchResponse(b.getId(), b.getFamilyId(), b.getName(), b.getParentBranchId(),
                origin, head, b.getDescription(), b.getCreatedAt(), b.getUpdatedAt(),
                personName(origin), personName(head),
                head != null && branchRepository.countAccountOfPerson(head) > 0,
                branchRepository.countPersons(b.getId()));
    }

    private String personName(UUID personId) {
        return personId == null ? null : branchRepository.findPersonName(personId).orElse(null);
    }

    /**
     * Khóa dòng họ rồi mới đọc chi. PermissionGuard và getSubtreeIds nạp cả cây chi, nếu nạp trước khi khóa thì
     * Hibernate dùng lại bản cũ đó và không thấy thay đổi của yêu cầu vừa xong trước.
     */
    private Branch lockAndFind(UUID branchId) {
        lockFamily(branchRepository.findFamilyId(branchId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001)));
        return find(branchId);
    }

    private void lockFamily(UUID familyId) {
        familyRepository.lockById(familyId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private void requireFamily(UUID familyId) {
        if (familyRepository.findByIdAndDeletedAtIsNull(familyId).isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
    }

    private void requireParent(UUID familyId, UUID parentId) {
        if (parentId != null && !find(parentId).getFamilyId().equals(familyId)) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
    }

    private void requirePerson(UUID familyId, UUID personId) {
        if (personId != null && branchRepository.countPersonInFamily(personId, familyId) == 0) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
    }

    private void audit(AuditAction action, Branch branch) {
        auditLogger.log(action, "BRANCH", branch.getId(), branch.getFamilyId(), null);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text;
    }

    private Branch find(UUID branchId) {
        return branchRepository.findByIdAndDeletedAtIsNull(branchId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BranchView> findBranch(UUID id) {
        return branchRepository.findByIdAndDeletedAtIsNull(id)
                .map(b -> new BranchView(b.getId(), b.getFamilyId(), b.getName(), b.getParentBranchId(),
                        b.getOriginPersonId(), b.getHeadPersonId()));
    }
}

package com.giapha.modules.genealogy.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.community.api.MediaQuery;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.dto.PersonFilter;
import com.giapha.modules.genealogy.dto.PersonRequest;
import com.giapha.modules.genealogy.dto.PersonUpdateRequest;
import com.giapha.modules.genealogy.dto.PersonResponse;
import com.giapha.modules.genealogy.entity.Branch;
import com.giapha.modules.genealogy.entity.Person;
import com.giapha.modules.genealogy.repository.BranchRepository;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import com.giapha.modules.genealogy.repository.PersonRelations;
import com.giapha.modules.genealogy.repository.PersonRepository;
import com.giapha.modules.genealogy.repository.PersonSearch;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PersonService {
    private final PersonRepository people;
    private final FamilyRepository families;
    private final PersonRelations relations;
    private final BranchQuery branches;
    private final BranchRepository branchRepository;
    private final PermissionGuard guard;
    private final AuditLogger audit;
    private final PersonPrivacyPolicy privacy;
    private final PersonAccess access;
    private final PersonDates dates;
    private final Clock clock;
    private final MediaQuery media;

    public PersonService(PersonRepository people, FamilyRepository families, PersonRelations relations,
                         BranchQuery branches, BranchRepository branchRepository,
                         PermissionGuard guard, AuditLogger audit,
                         PersonPrivacyPolicy privacy, PersonAccess access, PersonDates dates, Clock clock,
                         MediaQuery media) {
        this.people = people;
        this.families = families;
        this.relations = relations;
        this.branches = branches;
        this.branchRepository = branchRepository;
        this.guard = guard;
        this.audit = audit;
        this.privacy = privacy;
        this.access = access;
        this.dates = dates;
        this.media = media;
        this.clock = clock.withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    public Page<PersonResponse> list(UUID family, PersonFilter filter) {
        requireFamily(family);
        var page = PersonSearch.page(filter);
        checkBranch(family, filter.branchId());
        var scope = access.scope(family, today());
        var graph = relations.load(family);
        var result = people.findAll(PersonSearch.where(family, filter, scope, graph), page);
        return new PageImpl<>(privacy.project(family, result.getContent(), scope, graph),
                page, result.getTotalElements());
    }

    public PersonResponse read(UUID id) {
        Person p = find(id);
        requireFamily(p.getFamilyId());
        return response(p);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PersonResponse create(UUID family, PersonRequest request) {
        lockFamily(family);
        guard.requireMember(family);
        checkBranch(family, request.branchId());
        guard.requireManager(family, request.branchId());
        Person p = new Person(family, Boolean.TRUE.equals(request.isDeceased()));
        return write(p, request, AuditAction.PERSON_CREATED);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PersonResponse update(UUID id, PersonUpdateRequest update) {
        Person p = lockAndFind(id);
        PersonRequest request = update.resolve(p.getBranchId());
        UUID family = p.getFamilyId();
        guard.requireMember(family);
        // FR-23: quản lý không sửa thay chính chủ. Chuyển chi luôn cần quyền ở cả hai đầu.
        boolean moving = !Objects.equals(request.branchId(), p.getBranchId());
        if (p.getUserId() != null && !p.getUserId().equals(CurrentUser.require().userId())) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        if (p.getUserId() == null || moving) guard.requireManager(family, p.getBranchId());
        if (moving) {
            checkBranch(family, request.branchId());
            guard.requireManager(family, request.branchId());
        }
        return write(p, request, AuditAction.PERSON_UPDATED);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(UUID id) {
        Person p = lockAndFind(id);
        guard.requireManager(p.getFamilyId(), p.getBranchId());
        if (relations.hasLinks(id)) {
            throw new ApiException(ErrorCode.CONFLICT_001,
                    "Cần gỡ các quan hệ cha mẹ – con hoặc hôn nhân trước khi xóa hồ sơ");
        }
        p.softDelete();
        people.saveAndFlush(p);
        audit.log(AuditAction.PERSON_DELETED, "PERSON", p.getId(), p.getFamilyId(), null);
        // Chi không được trỏ tới người đã xóa (FR-18, FR-24).
        for (Branch branch : branchRepository.findByFamilyIdAndDeletedAtIsNull(p.getFamilyId())) {
            if (branch.forgetPerson(p.getId())) {
                audit.log(AuditAction.BRANCH_UPDATED, "BRANCH", branch.getId(), p.getFamilyId(), null);
            }
        }
    }

    private PersonResponse write(Person p, PersonRequest request, AuditAction action) {
        var birth = dates.resolve(request, p.isDeceased(), today());
        if (p.getUserId() != null && PersonAccess.isChild(birth.date(), birth.year(), today())) {
            throw ApiException.invalidField("birthDate", "Hồ sơ đã gắn tài khoản phải đủ 16 tuổi");
        }
        LocalDate death = p.getDeathDate();
        if (death != null && (birth.date() != null ? birth.date().isAfter(death) : birth.year() > death.getYear())) {
            throw ApiException.invalidField("birthDate", "Ngày sinh không được sau ngày mất");
        }
        if (p.getId() != null && relations.conflictsWithBirth(p.getFamilyId(), p.getId(), birth.date(), birth.year())) {
            throw ApiException.invalidField("birthDate", "Cha mẹ phải sinh trước con");
        }
        UUID avatar = request.avatarMediaId() == null ? p.getAvatarMediaId() : request.avatarMediaId();
        if (avatar != null && !avatar.equals(p.getAvatarMediaId())) {
            var file = media.requireInFamily(avatar, p.getFamilyId());
            if (!"AVATAR".equals(file.ownerType()) || !file.mimeType().startsWith("image/")) {
                throw ApiException.invalidField("avatarMediaId", "Chọn đúng tệp ảnh đại diện của dòng họ");
            }
        }
        p.edit(request.fullName(), request.gender(), birth.date(), birth.year(), blankToNull(request.birthplace()),
                blankToNull(request.currentProvince()), blankToNull(request.currentAddress()), request.branchId(),
                avatar, blankToNull(request.note()));
        Person saved = people.saveAndFlush(p);
        audit.log(action, "PERSON", saved.getId(), saved.getFamilyId(), null);
        return response(saved);
    }

    private PersonResponse response(Person p) {
        UUID family = p.getFamilyId();
        return privacy.project(family, List.of(p), access.scope(family, today()), relations.load(family)).get(0);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private Person find(UUID id) {
        return people.findByIdAndDeletedAtIsNull(id).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private void requireFamily(UUID familyId) {
        guard.requireMember(familyId);
        families.findByIdAndDeletedAtIsNull(familyId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private void checkBranch(UUID family, UUID branch) {
        if (branch != null && !family.equals(branches.getBranch(branch).familyId())) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
    }

    private void lockFamily(UUID family) {
        families.lockById(family).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private Person lockAndFind(UUID id) {
        UUID family = people.findFamilyId(id).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        lockFamily(family);
        return find(id);
    }
}

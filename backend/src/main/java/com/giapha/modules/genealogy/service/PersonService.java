package com.giapha.modules.genealogy.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.UserCommand;
import com.giapha.modules.community.api.MediaQuery;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.api.PersonCommand;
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
import jakarta.validation.Validator;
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
public class PersonService implements PersonCommand {
    private final Validator validator;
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
    private final MembershipQuery memberships;
    private final UserCommand users;

    public PersonService(Validator validator, PersonRepository people, FamilyRepository families, PersonRelations relations,
                         BranchQuery branches, BranchRepository branchRepository,
                         PermissionGuard guard, AuditLogger audit,
                         PersonPrivacyPolicy privacy, PersonAccess access, PersonDates dates, Clock clock,
                         MediaQuery media, MembershipQuery memberships, UserCommand users) {
        this.people = people;
        this.validator = validator;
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
        this.memberships = memberships;
        this.users = users;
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
        return response(createEntity(family, request));
    }

    private Person createEntity(UUID family, PersonRequest request) {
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
        return response(updateFields(p, update.resolve(p.getBranchId())));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UUID createPerson(UUID familyId, Profile profile, boolean deceased) {
        PersonRequest request = checked(profile, deceased);
        return createEntity(familyId, request).getId();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updatePerson(UUID familyId, UUID personId, Profile profile) {
        Person p = lockAndFind(personId);
        if (!p.getFamilyId().equals(familyId)) throw new ApiException(ErrorCode.PERM_001);
        updateFields(p, checked(profile, null));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void linkAccount(UUID familyId, UUID personId, UUID userId, String reason) {
        Person p = lockAndFind(personId);
        if (!p.getFamilyId().equals(familyId)) throw new ApiException(ErrorCode.PERM_001);
        guard.requireManager(familyId, p.getBranchId());
        var membership = memberships.getMembership(userId);
        if (membership == null || !familyId.equals(membership.familyId())) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        if (PersonAccess.isChild(p.getBirthDate(), p.getBirthYear(), today())) {
            throw ApiException.invalidField("personId", "Hồ sơ phải đủ 16 tuổi mới được gắn tài khoản");
        }
        if (people.findByUserIdAndDeletedAtIsNull(userId).filter(linked -> !linked.getId().equals(personId)).isPresent()) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Tài khoản đã được gắn với hồ sơ khác.");
        }
        if (userId.equals(p.getUserId())) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Tài khoản đã được gắn với hồ sơ này.");
        }
        if (p.getUserId() != null) {
            if (reason == null || reason.isBlank() || reason.strip().length() > 255) {
                throw ApiException.invalidField("reason", "Cần nhập lý do thay tài khoản, tối đa 255 ký tự.");
            }
            users.lock(p.getUserId(), reason.strip());
        }
        p.linkAccount(userId);
        people.saveAndFlush(p);
        audit.log(AuditAction.PERSON_UPDATED, "PERSON", p.getId(), familyId,
                java.util.Map.of("accountChanged", true));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void unlinkAccount(UUID familyId, UUID personId, UUID userId) {
        Person p = lockAndFind(personId);
        if (!p.getFamilyId().equals(familyId)) throw new ApiException(ErrorCode.PERM_001);
        guard.requireManager(familyId, p.getBranchId());
        if (!userId.equals(p.getUserId())) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Tài khoản không còn được gắn với hồ sơ này.");
        }
        p.unlinkAccount();
        people.saveAndFlush(p);
        audit.log(AuditAction.PERSON_UPDATED, "PERSON", p.getId(), familyId,
                java.util.Map.of("accountUnlinked", true));
    }

    private PersonRequest checked(Profile profile, Boolean deceased) {
        if (profile == null) throw ApiException.invalidField("profile", "Thiếu thông tin hồ sơ");
        var request = new PersonRequest(profile.fullName(), profile.gender(), profile.birthDate(), null,
                profile.birthYear(), profile.birthplace(), profile.currentProvince(), profile.currentAddress(),
                profile.branchId(), profile.avatarMediaId(), profile.note(), deceased);
        for (var error : validator.validate(request)) {
            throw ApiException.invalidField(error.getPropertyPath().toString(), error.getMessage());
        }
        return request;
    }

    private Person updateFields(Person p, PersonRequest request) {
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

    private Person write(Person p, PersonRequest request, AuditAction action) {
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
        return saved;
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

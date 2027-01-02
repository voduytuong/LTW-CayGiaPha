package com.giapha.modules.genealogy.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.genealogy.api.RelationCommand;
import com.giapha.modules.genealogy.dto.DivorceRequest;
import com.giapha.modules.genealogy.dto.LinkParentRequest;
import com.giapha.modules.genealogy.dto.MarriageRequest;
import com.giapha.modules.genealogy.dto.MarriageResponse;
import com.giapha.modules.genealogy.dto.ParentChildResponse;
import com.giapha.modules.genealogy.entity.Marriage;
import com.giapha.modules.genealogy.entity.MarriageStatus;
import com.giapha.modules.genealogy.entity.ParentChild;
import com.giapha.modules.genealogy.entity.ParentChildKind;
import com.giapha.modules.genealogy.entity.ParentRole;
import com.giapha.modules.genealogy.entity.Person;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import com.giapha.modules.genealogy.repository.MarriageRepository;
import com.giapha.modules.genealogy.repository.ParentChildRepository;
import com.giapha.modules.genealogy.repository.PersonRelations;
import com.giapha.modules.genealogy.repository.PersonRepository;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RelationService implements RelationCommand {

    private final Validator validator;
    private final PersonRepository people;
    private final FamilyRepository families;
    private final ParentChildRepository parentChildren;
    private final MarriageRepository marriages;
    private final PersonRelations relations;
    private final PermissionGuard guard;
    private final AuditLogger audit;

    public RelationService(Validator validator, PersonRepository people, FamilyRepository families,
                          ParentChildRepository parentChildren, MarriageRepository marriages,
                          PersonRelations relations, PermissionGuard guard, AuditLogger audit) {
        this.validator = validator;
        this.people = people;
        this.families = families;
        this.parentChildren = parentChildren;
        this.marriages = marriages;
        this.relations = relations;
        this.guard = guard;
        this.audit = audit;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ParentChildResponse recordParent(UUID childId, LinkParentRequest request) {
        validate(request);
        Person child = lockPerson(childId);
        return ParentChildResponse.from(recordParentInternal(child, request));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UUID linkParent(UUID familyId, UUID parentId, UUID childId, ParentRole role, ParentChildKind kind) {
        Person child = lockPerson(childId);
        if (!familyId.equals(child.getFamilyId())) throw new ApiException(ErrorCode.PERM_001);
        LinkParentRequest request = new LinkParentRequest(parentId, role, kind);
        validate(request);
        return recordParentInternal(child, request).getId();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void unlinkParent(UUID childId, UUID parentId) {
        Person child = lockPerson(childId);
        ParentChild relation = parentChildren.findByParentIdAndChildIdAndDeletedAtIsNull(parentId, childId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        Person parent = find(parentId);
        requireSameFamily(child, parent);
        requireManager(child, parent);
        relation.softDelete();
        audit.log(AuditAction.PARENT_CHILD_UNLINKED, "PARENT_CHILD", relation.getId(), child.getFamilyId(),
                Map.of("parentId", parentId, "childId", childId));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MarriageResponse recordMarriage(MarriageRequest request) {
        for (var error : validator.validate(request)) {
            throw ApiException.invalidField(error.getPropertyPath().toString(), error.getMessage());
        }
        Marriage marriage = createMarriageEntity(request.person1Id(), request.person2Id(), request.startDate());
        return MarriageResponse.from(marriage);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MarriageView createMarriage(UUID familyId, UUID person1Id, UUID person2Id, LocalDate startDate) {
        Marriage marriage = createMarriageEntity(familyId, person1Id, person2Id, startDate);
        return marriageView(marriage);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MarriageResponse divorce(UUID marriageId, DivorceRequest request) {
        for (var error : validator.validate(request)) {
            throw ApiException.invalidField(error.getPropertyPath().toString(), error.getMessage());
        }
        Marriage marriage = lockMarriage(marriageId);
        Person first = find(marriage.getPerson1Id());
        Person second = find(marriage.getPerson2Id());
        requireSameFamily(first, second);
        requireDivorcePermission(first, second);
        if (marriage.getStatus() != MarriageStatus.MARRIED) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Hôn nhân không còn hiệu lực.");
        }
        if (request.endDate() != null && marriage.getStartDate() != null
                && request.endDate().isBefore(marriage.getStartDate())) {
            throw ApiException.invalidField("endDate", "Ngày kết thúc không được trước ngày bắt đầu.");
        }
        marriage.divorce(request.endDate());
        marriages.saveAndFlush(marriage);
        audit.log(AuditAction.MARRIAGE_DIVORCED, "MARRIAGE", marriage.getId(), first.getFamilyId(), null);
        return MarriageResponse.from(marriage);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void unlinkMarriage(UUID marriageId) {
        Marriage marriage = lockMarriage(marriageId);
        Person first = find(marriage.getPerson1Id());
        Person second = find(marriage.getPerson2Id());
        requireSameFamily(first, second);
        guard.requireManager(first.getFamilyId(), first.getBranchId());
        guard.requireManager(second.getFamilyId(), second.getBranchId());
        marriage.softDelete();
        audit.log(AuditAction.MARRIAGE_UNLINKED, "MARRIAGE", marriage.getId(), first.getFamilyId(), null);
    }

    @Override
    @Transactional(readOnly = true)
    public int generationOf(UUID personId) {
        Person person = find(personId);
        guard.requireMember(person.getFamilyId());
        return relations.load(person.getFamilyId()).generation(personId);
    }

    private Marriage createMarriageEntity(UUID person1Id, UUID person2Id, LocalDate startDate) {
        Person first = lockPerson(person1Id);
        return createMarriageEntity(first.getFamilyId(), person1Id, person2Id, startDate);
    }

    private Marriage createMarriageEntity(UUID familyId, UUID person1Id, UUID person2Id, LocalDate startDate) {
        families.lockById(familyId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        Person first = find(person1Id);
        Person second = find(person2Id);
        requireSameFamily(first, second);
        requireManager(first, second);
        if (person1Id.equals(person2Id)) {
            throw ApiException.invalidField("person2Id", "Hai bên phải là hai người khác nhau.");
        }
        if (first.isDeceased() || second.isDeceased() || relations.areCloseRelatives(familyId, person1Id, person2Id)) {
            throw ApiException.invalidField("person2Id",
                    "Hai bên phải còn sống, không trực hệ và không là anh chị em ruột.");
        }
        if (relations.hasCurrentMarriage(familyId, person1Id) || relations.hasCurrentMarriage(familyId, person2Id)) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Một trong hai người đang có hôn nhân MARRIED.");
        }
        Marriage saved = marriages.saveAndFlush(new Marriage(person1Id, person2Id, startDate));
        audit.log(AuditAction.MARRIAGE_CREATED, "MARRIAGE", saved.getId(), familyId,
                Map.of("person1Id", person1Id, "person2Id", person2Id));
        return saved;
    }

    private ParentChild recordParentInternal(Person child, LinkParentRequest request) {
        Person parent = find(request.parentId());
        requireSameFamily(child, parent);
        requireManager(child, parent);
        validateParent(parent, child, request.parentRole());
        UUID familyId = child.getFamilyId();
        if (relations.hasPair(familyId, parent.getId(), child.getId())) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Cặp cha mẹ và con đã tồn tại.");
        }
        if (request.kind() == ParentChildKind.BIOLOGICAL
                && relations.hasBiologicalRole(familyId, child.getId(), request.parentRole().name())) {
            throw new ApiException(ErrorCode.GEN_001);
        }
        if (relations.createsCycle(familyId, parent.getId(), child.getId())) {
            throw new ApiException(ErrorCode.GEN_002);
        }
        ParentChild saved = parentChildren.saveAndFlush(new ParentChild(parent.getId(), child.getId(),
                request.parentRole(), request.kind()));
        UUID branchId = relations.preferredParentBranch(familyId, child.getId());
        relations.assignBranchIfMissing(child.getId(), branchId, CurrentUser.require().userId());
        audit.log(AuditAction.PARENT_CHILD_LINKED, "PARENT_CHILD", saved.getId(), familyId,
                Map.of("parentId", parent.getId(), "childId", child.getId(), "kind", request.kind().name()));
        return saved;
    }

    private void validate(LinkParentRequest request) {
        for (var error : validator.validate(request)) {
            throw ApiException.invalidField(error.getPropertyPath().toString(), error.getMessage());
        }
    }

    private void validateParent(Person parent, Person child, ParentRole role) {
        if (parent.getId().equals(child.getId())) {
            throw ApiException.invalidField("parentId", "Cha hoặc mẹ phải khác người con.");
        }
        if (parent.getBirthDate() != null && child.getBirthDate() != null
                && !parent.getBirthDate().isBefore(child.getBirthDate())) {
            throw ApiException.invalidField("parentId", "Cha hoặc mẹ phải sinh trước con.");
        }
        Integer parentYear = parent.getBirthYear();
        Integer childYear = child.getBirthYear();
        if (parentYear != null && childYear != null && parentYear > childYear) {
            throw ApiException.invalidField("parentId", "Cha hoặc mẹ phải sinh trước con.");
        }
        if (parent.getBirthDate() != null && childYear != null
                && parent.getBirthDate().getYear() > childYear) {
            throw ApiException.invalidField("parentId", "Cha hoặc mẹ phải sinh trước con.");
        }
        if (parentYear != null && child.getBirthDate() != null
                && parentYear > child.getBirthDate().getYear()) {
            throw ApiException.invalidField("parentId", "Cha hoặc mẹ phải sinh trước con.");
        }
    }

    private void requireDivorcePermission(Person first, Person second) {
        UUID current = CurrentUser.require().userId();
        if (current.equals(first.getUserId()) || current.equals(second.getUserId())) return;
        guard.requireManager(first.getFamilyId(), first.getBranchId());
        guard.requireManager(second.getFamilyId(), second.getBranchId());
    }

    private void requireManager(Person first, Person second) {
        guard.requireManager(first.getFamilyId(), first.getBranchId());
        guard.requireManager(second.getFamilyId(), second.getBranchId());
    }

    private void requireSameFamily(Person first, Person second) {
        if (!first.getFamilyId().equals(second.getFamilyId())) {
            throw new ApiException(ErrorCode.PERM_001);
        }
    }

    private Person lockPerson(UUID personId) {
        UUID familyId = people.findFamilyId(personId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        families.lockById(familyId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        return find(personId);
    }

    private Marriage lockMarriage(UUID marriageId) {
        Marriage initial = marriages.findByIdAndDeletedAtIsNull(marriageId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        Person first = find(initial.getPerson1Id());
        families.lockById(first.getFamilyId()).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        return marriages.findByIdAndDeletedAtIsNull(marriageId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private Person find(UUID personId) {
        return people.findByIdAndDeletedAtIsNull(personId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private static MarriageView marriageView(Marriage marriage) {
        return new MarriageView(marriage.getId(), marriage.getPerson1Id(), marriage.getPerson2Id(),
                marriage.getStatus().name(), marriage.getStartDate(), marriage.getEndDate());
    }
}
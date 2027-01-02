package com.giapha.modules.genealogy.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.PermissionGuard;
import com.giapha.common.util.TextNormalizer;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.api.PersonQuery;
import com.giapha.modules.genealogy.entity.Person;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import com.giapha.modules.genealogy.repository.PersonRelations;
import com.giapha.modules.genealogy.repository.PersonRepository;
import com.giapha.modules.genealogy.service.PersonAccess.Scope;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PersonQueryService implements PersonQuery {
    private final PersonRepository people;
    private final FamilyRepository families;
    private final PermissionGuard guard;
    private final PersonAccess access;
    private final Clock clock;
    private final BranchQuery branches;
    private final PersonRelations relations;

    public PersonQueryService(PersonRepository people, FamilyRepository families,
                              PermissionGuard guard, PersonAccess access, Clock clock,
                              BranchQuery branches, PersonRelations relations) {
        this.people = people;
        this.families = families;
        this.guard = guard;
        this.access = access;
        this.clock = clock.withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
        this.branches = branches;
        this.relations = relations;
    }

    @Override
    public PersonView getPerson(UUID personId) {
        Person p = people.findByIdAndDeletedAtIsNull(personId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        requireFamily(p.getFamilyId());
        return tree(p, access.scope(p.getFamilyId(), LocalDate.now(clock)));
    }

    @Override
    public List<PersonView> listByFamily(UUID familyId) {
        requireFamily(familyId);
        var scope = access.scope(familyId, LocalDate.now(clock));
        return people.findByFamilyIdAndDeletedAtIsNullOrderBySearchNameAscIdAsc(familyId).stream()
                .map(p -> tree(p, scope)).toList();
    }

    @Override
    public List<PersonMatch> findMatches(UUID familyId, UUID branchId, String fullName, LocalDate birthDate) {
        requireFamily(familyId);
        guard.requireManager(familyId, branchId);
        if (fullName == null || fullName.isBlank()) {
            throw ApiException.invalidField("fullName", "Cần nhập họ và tên để gợi ý hồ sơ.");
        }
        if (branchId != null && !familyId.equals(branches.getBranch(branchId).familyId())) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        Set<UUID> scope = branchId == null ? Set.of()
                : branches.getSubtreeIds(branchId);
        return people.findByFamilyIdAndSearchNameAndUserIdIsNullAndDeletedAtIsNullOrderByIdAsc(
                        familyId, TextNormalizer.toSearchName(fullName))
                .stream()
                .filter(p -> birthDate != null && birthDate.equals(p.getBirthDate()))
                .filter(p -> branchId == null || scope.contains(p.getBranchId()))
                .map(p -> new PersonMatch(p.getId(), p.getFullName(), p.getBirthDate(),
                        p.getBirthYear(), p.getBranchId()))
                .toList();
    }

    @Override
    public Set<UUID> descendantsOf(UUID personId) {
        Person person = people.findByIdAndDeletedAtIsNull(personId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        requireFamily(person.getFamilyId());
        return relations.descendantsOf(person.getFamilyId(), personId);
    }

    private PersonView tree(Person p, Scope scope) {
        boolean normal = scope.full(p) || !scope.child(p);
        Integer deathYear = normal && p.isDeceased() && p.getDeathDate() != null
                ? p.getDeathDate().getYear() : null;
        return new PersonView(p.getId(), p.getFamilyId(), normal ? p.getBranchId() : null, p.getFullName(),
                normal ? p.getGender() : null, p.getBirthYear(), deathYear,
                normal ? p.isDeceased() : null,
                normal ? p.getAvatarMediaId() : null);
    }

    private void requireFamily(UUID family) {
        guard.requireMember(family);
        families.findByIdAndDeletedAtIsNull(family).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }
}

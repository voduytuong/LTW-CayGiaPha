package com.giapha.modules.genealogy.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.genealogy.api.PersonQuery;
import com.giapha.modules.genealogy.entity.Person;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import com.giapha.modules.genealogy.repository.PersonRepository;
import com.giapha.modules.genealogy.service.PersonAccess.Scope;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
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

    public PersonQueryService(PersonRepository people, FamilyRepository families,
                              PermissionGuard guard, PersonAccess access, Clock clock) {
        this.people = people;
        this.families = families;
        this.guard = guard;
        this.access = access;
        this.clock = clock.withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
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

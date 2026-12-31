package com.giapha.modules.genealogy.service;

import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.auth.api.UserQuery.UserContact;
import com.giapha.modules.directory.api.ProfileQuery;
import com.giapha.modules.genealogy.dto.PersonResponse;
import com.giapha.modules.genealogy.entity.Person;
import com.giapha.modules.genealogy.repository.PersonRelations.Graph;
import com.giapha.modules.genealogy.service.PersonAccess.Scope;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class PersonPrivacyPolicy {
    private final PersonDates dates;
    private final ProfileQuery profiles;

    private final UserQuery users;

    public PersonPrivacyPolicy(PersonDates dates, ProfileQuery profiles, UserQuery users) {
        this.users = users;
        this.dates = dates;
        this.profiles = profiles;
    }

    public List<PersonResponse> project(UUID family, List<Person> people, Scope scope, Graph graph) {
        List<UUID> allowed = people.stream().filter(p -> scope.full(p) || (!scope.child(p) && !p.isDeceased()))
                .map(Person::getId).toList();
        var directory = profiles.findProfiles(family, allowed);
        // UserQuery không kiểm quyền. Lọc trước khi truy vấn, kể cả khi chỉ đọc một hồ sơ.
        var ids = people.stream().filter(scope::full).map(Person::getUserId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        var contacts = ids.isEmpty() ? java.util.Map.<UUID, UserContact>of() : users.getContacts(ids);
        return people.stream().map(p -> view(p, scope, graph, directory.get(p.getId()),
                scope.full(p) && p.getUserId() != null ? contacts.get(p.getUserId()) : null)).toList();
    }

    private PersonResponse view(Person p, Scope scope, Graph graph, ProfileQuery.Profile profile,
                                UserContact contact) {
        UUID id = p.getId();
        var links = graph.relatives(id);
        if (!scope.full(p)) {
            if (scope.child(p)) {
                return new PersonResponse.Child(p.getFullName(), p.getBirthYear(), links);
            }
            if (p.isDeceased()) {
                return new PersonResponse.Deceased(id, p.getFullName(), p.getBirthYear(), p.getGender(),
                        p.getAvatarMediaId(), p.getDeathDate(), p.getBurialPlace());
            }
            return new PersonResponse.Member(id, p.getFullName(), p.getBirthYear(), p.getBranchId(),
                    graph.generation(id), p.getCurrentProvince(), links, profile);
        }
        boolean dead = p.isDeceased();
        var anniversary = dead && p.getDeathLunarDay() != null && p.getDeathLunarMonth() != null
                ? new PersonResponse.Anniversary(p.getDeathLunarDay(), p.getDeathLunarMonth(), p.isDeathLunarLeap())
                : null;
        return new PersonResponse.Managed(id, p.getFullName(), p.getGender(), p.getBranchId(),
                graph.generation(id), p.getBirthYear(), p.getBirthDate(), dates.lunar(p.getBirthDate()),
                p.getBirthplace(), p.getCurrentProvince(), p.getCurrentAddress(), p.getNote(), p.getAvatarMediaId(),
                dead, dead ? p.getDeathDate() : null, dead ? dates.lunar(p.getDeathDate()) : null,
                dead && p.getDeathTime() != null ? p.getDeathTime().format(DateTimeFormatter.ISO_LOCAL_TIME) : null,
                dead ? p.getBurialPlace() : null, anniversary, dead ? p.isHoldAnniversary() : null, links, profile,
                contact == null ? null : contact.phone(), contact == null ? null : contact.email());
    }
}

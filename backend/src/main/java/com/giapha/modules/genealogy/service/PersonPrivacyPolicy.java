package com.giapha.modules.genealogy.service;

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

    public PersonPrivacyPolicy(PersonDates dates, ProfileQuery profiles) {
        this.dates = dates;
        this.profiles = profiles;
    }

    public List<PersonResponse> project(UUID family, List<Person> people, Scope scope, Graph graph) {
        List<UUID> allowed = people.stream().filter(p -> scope.full(p) || (!scope.child(p) && !p.isDeceased()))
                .map(Person::getId).toList();
        var directory = profiles.findProfiles(family, allowed);
        return people.stream().map(p -> view(p, scope, graph, directory.get(p.getId()))).toList();
    }

    private PersonResponse view(Person p, Scope scope, Graph graph, ProfileQuery.Profile profile) {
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
                dead ? p.getBurialPlace() : null, anniversary, dead ? p.isHoldAnniversary() : null, links, profile);
    }
}

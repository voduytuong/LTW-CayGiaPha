package com.giapha.modules.genealogy.service;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.UserCommand;
import com.giapha.modules.genealogy.dto.MarkDeathRequest;
import com.giapha.modules.genealogy.dto.MarkDeathRequest.Anniversary;
import com.giapha.modules.genealogy.dto.PersonRequest;
import com.giapha.modules.genealogy.entity.Family;
import com.giapha.modules.genealogy.entity.Person;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import com.giapha.modules.genealogy.repository.PersonDeathRepository;
import com.giapha.modules.genealogy.repository.PersonRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class DeathServiceTest {
    private final UUID familyId = UUID.randomUUID();
    private final UUID personId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();

    private PersonRepository people;
    private FamilyRepository families;
    private PersonDeathRepository deaths;
    private PersonDates dates;
    private PersonDates.Converter calendar;
    private PermissionGuard guard;
    private UserCommand users;
    private AuditLogger audit;
    private DeathService service;
    private Person person;

    @BeforeEach
    void setUp() {
        people = Mockito.mock(PersonRepository.class);
        families = Mockito.mock(FamilyRepository.class);
        deaths = Mockito.mock(PersonDeathRepository.class);
        dates = Mockito.mock(PersonDates.class);
        calendar = Mockito.mock(PersonDates.Converter.class);
        guard = Mockito.mock(PermissionGuard.class);
        users = Mockito.mock(UserCommand.class);
        audit = Mockito.mock(AuditLogger.class);
        service = new DeathService(people, families, deaths, dates, calendar, guard, users, audit,
                Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC));
        person = Mockito.mock(Person.class);

        when(people.findFamilyId(personId)).thenReturn(Optional.of(familyId));
        when(families.lockById(familyId)).thenReturn(Optional.of(Mockito.mock(Family.class)));
        when(people.findByIdAndDeletedAtIsNull(personId)).thenReturn(Optional.of(person));
        when(person.getId()).thenReturn(personId);
        when(person.getFamilyId()).thenReturn(familyId);
        when(person.getBranchId()).thenReturn(null);
        when(person.isDeceased()).thenReturn(false);
        when(person.getBirthDate()).thenReturn(LocalDate.of(1900, 1, 1));
        when(person.getBirthYear()).thenReturn(1900);
        when(person.getUserId()).thenReturn(actorId);
        when(people.saveAndFlush(person)).thenReturn(person);

        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(actorId, UUID.randomUUID(), Set.of("MEMBER")), null, List.of()));
        SecurityContextHolder.setContext(context);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void marksDeathAndLocksLinkedAccountInSameOperation() {
        LocalDate deathDate = LocalDate.of(1985, 1, 21);
        when(dates.lunar(deathDate)).thenReturn(new PersonRequest.Lunar(1, 1, 1985, false));

        service.mark(personId, new MarkDeathRequest(deathDate, null, null, null, null));

        verify(person).markDeceased(deathDate, null, null, new Anniversary(1, 1, false));
        verify(deaths).markCurrentMarriagesWidowed(
                familyId, personId, deathDate, actorId, Instant.parse("2026-12-01T00:00:00Z"));
        verify(users).lock(actorId, "Đã mất");
    }
}
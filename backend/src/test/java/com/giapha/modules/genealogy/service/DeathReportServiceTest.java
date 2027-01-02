package com.giapha.modules.genealogy.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.community.api.NotificationCommand;
import com.giapha.modules.genealogy.repository.DeathReportRepository;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import com.giapha.modules.genealogy.repository.PersonDeathRepository;
import com.giapha.modules.genealogy.repository.PersonRepository;
import java.time.Clock;
import java.time.Instant;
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

class DeathReportServiceTest {
    private final UUID familyId = UUID.randomUUID();
    private final UUID personId = UUID.randomUUID();
    private final UUID reporterId = UUID.randomUUID();
    private final UUID confirmerId = UUID.randomUUID();

    private DeathReportRepository reports;
    private PersonRepository people;
    private FamilyRepository families;
    private MembershipQuery memberships;
    private PersonDeathRepository deaths;
    private DeathService deathService;
    private NotificationCommand notifications;
    private AuditLogger audit;
    private DeathReportService service;

    @BeforeEach
    void setUp() {
        reports = Mockito.mock(DeathReportRepository.class);
        people = Mockito.mock(PersonRepository.class);
        families = Mockito.mock(FamilyRepository.class);
        memberships = Mockito.mock(MembershipQuery.class);
        deaths = Mockito.mock(PersonDeathRepository.class);
        var dates = Mockito.mock(PersonDates.class);
        var calendar = Mockito.mock(PersonDates.Converter.class);
        deathService = Mockito.mock(DeathService.class);
        notifications = Mockito.mock(NotificationCommand.class);
        audit = Mockito.mock(AuditLogger.class);
        service = new DeathReportService(reports, deaths, people, families, memberships, dates,
                calendar, deathService, notifications, audit,
                Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC));
        when(people.findFamilyId(personId)).thenReturn(Optional.of(familyId));
        when(families.lockById(familyId)).thenReturn(Optional.of(Mockito.mock(
                com.giapha.modules.genealogy.entity.Family.class)));
        var target = Mockito.mock(com.giapha.modules.genealogy.entity.Person.class);
        when(target.getFamilyId()).thenReturn(familyId);
        when(people.findByIdAndDeletedAtIsNull(personId)).thenReturn(Optional.of(target));
        when(memberships.getMembership(reporterId)).thenReturn(new MembershipView(familyId, null, "MEMBER"));

        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(reporterId, UUID.randomUUID(), Set.of("MEMBER")), null, List.of()));
        SecurityContextHolder.setContext(context);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsReporterFromConfirmingTheirOwnReport() {
        var reportId = UUID.randomUUID();
        when(reports.findForUpdate(reportId)).thenReturn(Optional.of(new DeathReportRepository.Report(
                reportId, familyId, personId, reporterId, null, java.time.LocalDate.of(2026, 11, 30),
                "PENDING", Instant.parse("2026-11-30T00:00:00Z"))));

        assertThatThrownBy(() -> service.confirm(personId, reportId))
                .isInstanceOf(ApiException.class);

        verify(reports, never()).changeStatus(Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.any(), Mockito.any());
    }

    @Test
    void expiresAtSevenDaysWithoutApplyingDeathToPerson() {
        var reportId = UUID.randomUUID();
        var report = new DeathReportRepository.Report(reportId, familyId, personId, reporterId, null,
                java.time.LocalDate.of(2026, 11, 30), "PENDING", Instant.parse("2026-11-24T00:00:00Z"));
        when(reports.findForUpdate(reportId)).thenReturn(Optional.of(report));
        when(memberships.getMembership(confirmerId)).thenReturn(new MembershipView(familyId, null, "MEMBER"));
        var confirmer = Mockito.mock(com.giapha.modules.genealogy.entity.Person.class);
        UUID confirmerPersonId = UUID.randomUUID();
        when(confirmer.getFamilyId()).thenReturn(familyId);
        when(confirmer.getId()).thenReturn(confirmerPersonId);
        when(deaths.personIdByUser(confirmerId)).thenReturn(Optional.of(confirmerPersonId));
        when(people.findByIdAndDeletedAtIsNull(confirmerPersonId)).thenReturn(Optional.of(confirmer));
        when(deaths.canConfirm(familyId, personId, confirmerPersonId)).thenReturn(true);
        when(reports.changeStatus(reportId, "EXPIRED", null, null, Instant.parse("2026-12-01T00:00:00Z")))
                .thenReturn(1);

        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(confirmerId, UUID.randomUUID(), Set.of("MEMBER")), null, List.of()));
        SecurityContextHolder.setContext(context);

        var result = service.confirm(personId, reportId);

        org.assertj.core.api.Assertions.assertThat(result.expired()).isTrue();
        org.assertj.core.api.Assertions.assertThat(result.report().status()).isEqualTo("EXPIRED");
        verify(reports).changeStatus(reportId, "EXPIRED", null, null, Instant.parse("2026-12-01T00:00:00Z"));
        verify(notifications).create(familyId, reporterId,
                com.giapha.modules.community.entity.NotificationType.DEATH_REPORT_RESOLVED,
                "Báo mất đã được cập nhật", "Báo mất đã được cập nhật trạng thái: EXPIRED.",
                java.util.Map.of("deathReportId", reportId, "status", "EXPIRED"));
        verify(deathService, never()).markFromReport(Mockito.any(), Mockito.any(), Mockito.any());
    }
}
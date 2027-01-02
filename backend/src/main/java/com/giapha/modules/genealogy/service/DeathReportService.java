package com.giapha.modules.genealogy.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.community.api.NotificationCommand;
import com.giapha.modules.community.entity.NotificationType;
import com.giapha.modules.genealogy.dto.DeathReportRequest;
import com.giapha.modules.genealogy.dto.DeathReportResponse;
import com.giapha.modules.genealogy.entity.Person;
import com.giapha.modules.genealogy.repository.DeathReportRepository;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import com.giapha.modules.genealogy.repository.PersonDeathRepository;
import com.giapha.modules.genealogy.repository.PersonRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeathReportService {
    private static final Duration REPORT_WINDOW = Duration.ofDays(7);

    private final DeathReportRepository reports;
    private final PersonDeathRepository deaths;
    private final PersonRepository people;
    private final FamilyRepository families;
    private final MembershipQuery memberships;
    private final PersonDates dates;
    private final PersonDates.Converter calendar;
    private final DeathService deathService;
    private final NotificationCommand notifications;
    private final AuditLogger audit;
    private final Clock clock;

    public DeathReportService(DeathReportRepository reports, PersonDeathRepository deaths,
                              PersonRepository people, FamilyRepository families, MembershipQuery memberships,
                              PersonDates dates, PersonDates.Converter calendar,
                              DeathService deathService, NotificationCommand notifications,
                              AuditLogger audit, Clock clock) {
        this.reports = reports;
        this.deaths = deaths;
        this.people = people;
        this.families = families;
        this.memberships = memberships;
        this.dates = dates;
        this.calendar = calendar;
        this.deathService = deathService;
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock.withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DeathReportResponse submit(UUID personId, DeathReportRequest request) {
        Person target = lockAndFind(personId);
        UUID familyId = target.getFamilyId();
        AuthenticatedUser actor = CurrentUser.require();
        requireMembership(actor.userId(), familyId);
        Person reporter = deaths.personIdByUser(actor.userId()).flatMap(people::findByIdAndDeletedAtIsNull)
                .filter(p -> familyId.equals(p.getFamilyId()))
                .orElseThrow(() -> new ApiException(ErrorCode.PERM_001));
        if (!deaths.isBiologicalChild(target.getId(), reporter.getId())) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        if (target.isDeceased()) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Hồ sơ đã được đánh dấu mất.");
        }
        LocalDate deathDate = resolveDate(request, target);
        if (reports.hasPending(personId)) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Đã có báo mất đang chờ cho người này.");
        }

        var saved = reports.create(UUID.randomUUID(), familyId, personId, actor.userId(), deathDate,
                clock.instant().truncatedTo(ChronoUnit.SECONDS));
        var recipients = deaths.eligibleConfirmerUsers(familyId, personId, actor.userId());
        notifications.createBulk(familyId, recipients, NotificationType.DEATH_REPORT_SUBMITTED,
                "Có báo mất cần bạn xác nhận", "Có báo mất cần bạn xác nhận trong vòng 7 ngày.",
                Map.of("deathReportId", saved.id(), "personId", personId));
        audit.log(AuditAction.DEATH_REPORT_CREATED, "DEATH_REPORT", saved.id(), familyId,
                Map.of("personId", personId));
        return response(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConfirmationResult confirm(UUID personId, UUID reportId) {
        Person target = lockAndFind(personId);
        UUID familyId = target.getFamilyId();
        AuthenticatedUser actor = CurrentUser.require();
        requireMembership(actor.userId(), familyId);
        var report = reports.findForUpdate(reportId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        if (!report.personId().equals(personId) || !report.familyId().equals(familyId)) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
        if (!"PENDING".equals(report.status())) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Báo đã xác nhận hoặc hết hạn.");
        }
        if (report.reporterId().equals(actor.userId())) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        Person confirmer = deaths.personIdByUser(actor.userId()).flatMap(people::findByIdAndDeletedAtIsNull)
                .filter(p -> familyId.equals(p.getFamilyId()))
                .orElseThrow(() -> new ApiException(ErrorCode.PERM_001));
        if (!deaths.canConfirm(familyId, personId, confirmer.getId())) {
            throw new ApiException(ErrorCode.PERM_001);
        }

        var now = clock.instant();
        if (!now.isBefore(report.createdAt().plus(REPORT_WINDOW))) {
            expire(report, now);
            return new ConfirmationResult(response(report, "EXPIRED"), true);
        }
        if (target.isDeceased()) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Hồ sơ đã được đánh dấu mất.");
        }
        deathService.markFromReport(target, report.deathDate(), actor.userId());
        if (reports.changeStatus(reportId, "CONFIRMED", actor.userId(), actor.userId(), now) != 1) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Báo đã được xử lý.");
        }
        audit.log(AuditAction.DEATH_REPORT_CONFIRMED, "DEATH_REPORT", reportId, familyId,
                Map.of("personId", personId));
        notifyReporter(report, "CONFIRMED");
        var updated = reports.findForUpdate(reportId).orElseThrow();
        return new ConfirmationResult(response(updated), false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void expire(UUID reportId) {
        var initial = reports.find(reportId).orElse(null);
        if (initial == null) return;
        families.lockById(initial.familyId()).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        var report = reports.findForUpdate(reportId).orElse(null);
        if (report == null || !"PENDING".equals(report.status())) return;
        var now = clock.instant();
        if (now.isBefore(report.createdAt().plus(REPORT_WINDOW))) return;
        expire(report, now);
    }

    private void expire(DeathReportRepository.Report report, java.time.Instant now) {
        if (reports.changeStatus(report.id(), "EXPIRED", null, null, now) != 1) return;
        audit.logAs(null, null, AuditAction.DEATH_REPORT_EXPIRED, "DEATH_REPORT", report.id(),
                Map.of("personId", report.personId()));
        notifyReporter(report, "EXPIRED");
    }

    private void notifyReporter(DeathReportRepository.Report report, String status) {
        notifications.create(report.familyId(), report.reporterId(), NotificationType.DEATH_REPORT_RESOLVED,
                "Báo mất đã được cập nhật", "Báo mất đã được cập nhật trạng thái: " + status + ".",
                Map.of("deathReportId", report.id(), "status", status));
    }

    private LocalDate resolveDate(DeathReportRequest request, Person target) {
        LocalDate date = request.deathDate();
        if (request.deathLunarDate() != null) {
            try {
                date = calendar.toSolar(request.deathLunarDate());
            } catch (IllegalArgumentException ex) {
                throw ApiException.invalidField("deathLunarDate", "Ngày âm hoặc tháng nhuận không hợp lệ.");
            }
        }
        if (date == null || date.isAfter(LocalDate.now(clock)) || dates.lunar(date) == null) {
            throw ApiException.invalidField("deathDate", "Ngày mất không hợp lệ.");
        }
        if (target.getBirthDate() != null && date.isBefore(target.getBirthDate())) {
            throw ApiException.invalidField("deathDate", "Ngày mất không được trước ngày sinh.");
        }
        if (target.getBirthDate() == null && target.getBirthYear() != null
                && date.getYear() < target.getBirthYear()) {
            throw ApiException.invalidField("deathDate", "Ngày mất không được trước năm sinh.");
        }
        return date;
    }

    private void requireMembership(UUID userId, UUID familyId) {
        MembershipView membership = memberships.getMembership(userId);
        if (membership == null) {
            throw new ApiException(ErrorCode.PERM_002);
        }
        if (!familyId.equals(membership.familyId())) {
            throw new ApiException(ErrorCode.PERM_001);
        }
    }

    private Person lockAndFind(UUID personId) {
        UUID familyId = people.findFamilyId(personId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        families.lockById(familyId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        return people.findByIdAndDeletedAtIsNull(personId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private static DeathReportResponse response(DeathReportRepository.Report report) {
        return response(report, report.status());
    }

    private static DeathReportResponse response(DeathReportRepository.Report report, String status) {
        return new DeathReportResponse(report.id(), report.personId(), report.createdAt(), status, report.deathDate());
    }

    public record ConfirmationResult(DeathReportResponse report, boolean expired) {}
}
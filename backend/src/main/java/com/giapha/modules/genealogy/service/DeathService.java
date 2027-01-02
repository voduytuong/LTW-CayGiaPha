package com.giapha.modules.genealogy.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.UserCommand;
import com.giapha.modules.genealogy.dto.MarkDeathRequest;
import com.giapha.modules.genealogy.dto.MarkDeathRequest.Anniversary;
import com.giapha.modules.genealogy.entity.Person;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import com.giapha.modules.genealogy.repository.PersonDeathRepository;
import com.giapha.modules.genealogy.repository.PersonRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeathService {
    private final PersonRepository people;
    private final FamilyRepository families;
    private final PersonDeathRepository deaths;
    private final PersonDates dates;
    private final PersonDates.Converter calendar;
    private final PermissionGuard guard;
    private final UserCommand users;
    private final AuditLogger audit;
    private final Clock clock;

    public DeathService(PersonRepository people, FamilyRepository families, PersonDeathRepository deaths,
                        PersonDates dates, PersonDates.Converter calendar, PermissionGuard guard,
                        UserCommand users, AuditLogger audit, Clock clock) {
        this.people = people;
        this.families = families;
        this.deaths = deaths;
        this.dates = dates;
        this.calendar = calendar;
        this.guard = guard;
        this.users = users;
        this.audit = audit;
        this.clock = clock.withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void mark(UUID personId, MarkDeathRequest request) {
        Person person = lockAndFind(personId);
        guard.requireManager(person.getFamilyId(), person.getBranchId());
        if (person.isDeceased()) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Hồ sơ đã được đánh dấu mất.");
        }

        DeathDetails details = resolve(request, person);
        applyDeath(person, details.date(), request.deathTime(), blankToNull(request.burialPlace()),
                details.anniversary(), CurrentUser.require().userId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void clearMistakenDeath(UUID personId) {
        Person person = lockAndFind(personId);
        guard.requireManager(person.getFamilyId(), person.getBranchId());
        if (!person.isDeceased()) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Hồ sơ chưa được đánh dấu mất.");
        }
        if (person.getBirthDate() == null) {
            throw ApiException.invalidField("birthDate", "Cần bổ sung ngày sinh đầy đủ trước khi gỡ đánh dấu mất.");
        }

        UUID actorId = CurrentUser.require().userId();
        LocalDate markedDeathDate = person.getDeathDate();
        person.clearDeathMark();
        people.saveAndFlush(person);
        deaths.restoreWidowedMarriages(person.getFamilyId(), person.getId(), markedDeathDate, actorId, clock.instant());
        audit.log(AuditAction.PERSON_DEATH_MARK_CLEARED, "PERSON", person.getId(), person.getFamilyId(), null);
    }

    @Transactional
    public void markFromReport(Person person, LocalDate deathDate, UUID actorId) {
        if (person.isDeceased()) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Hồ sơ đã được đánh dấu mất.");
        }
        checkDeathDate(person, deathDate);
        Anniversary anniversary = anniversaryFor(deathDate);
        applyDeath(person, deathDate, null, null, anniversary, actorId);
    }

    private void applyDeath(Person person, LocalDate date, java.time.LocalTime time, String place,
                            Anniversary anniversary, UUID actorId) {
        person.markDeceased(date, time, place, anniversary);
        people.saveAndFlush(person);
        deaths.markCurrentMarriagesWidowed(person.getFamilyId(), person.getId(), date, actorId, clock.instant());
        if (person.getUserId() != null) {
            users.lock(person.getUserId(), "Đã mất");
        }
        audit.log(AuditAction.PERSON_MARKED_DECEASED, "PERSON", person.getId(), person.getFamilyId(),
                Map.of("hasDeathDate", date != null));
    }

    private DeathDetails resolve(MarkDeathRequest request, Person person) {
        LocalDate deathDate = request.deathDate();
        if (request.deathLunarDate() != null) {
            try {
                deathDate = calendar.toSolar(request.deathLunarDate());
            } catch (IllegalArgumentException ex) {
                throw ApiException.invalidField("deathLunarDate", "Ngày âm hoặc tháng nhuận không hợp lệ.");
            }
        }
        if (deathDate == null) {
            return new DeathDetails(null, request.anniversary());
        }
        checkDeathDate(person, deathDate);
        return new DeathDetails(deathDate, anniversaryFor(deathDate));
    }

    private void checkDeathDate(Person person, LocalDate deathDate) {
        if (deathDate == null || deathDate.isAfter(LocalDate.now(clock))) {
            throw ApiException.invalidField("deathDate", "Ngày mất không hợp lệ.");
        }
        Anniversary lunar = anniversaryFor(deathDate);
        if (lunar == null) {
            throw ApiException.invalidField("deathDate", "Ngày mất nằm ngoài khoảng lịch hỗ trợ.");
        }
        if (person.getBirthDate() != null && deathDate.isBefore(person.getBirthDate())) {
            throw ApiException.invalidField("deathDate", "Ngày mất không được trước ngày sinh.");
        }
        if (person.getBirthDate() == null && person.getBirthYear() != null
                && deathDate.getYear() < person.getBirthYear()) {
            throw ApiException.invalidField("deathDate", "Ngày mất không được trước năm sinh.");
        }
    }

    private Anniversary anniversaryFor(LocalDate date) {
        if (date == null) return null;
        var lunar = dates.lunar(date);
        return lunar == null ? null : new Anniversary(lunar.day(), lunar.month(), lunar.leap());
    }

    private Person lockAndFind(UUID personId) {
        UUID familyId = people.findFamilyId(personId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        families.lockById(familyId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        return people.findByIdAndDeletedAtIsNull(personId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private record DeathDetails(LocalDate date, Anniversary anniversary) {}
}
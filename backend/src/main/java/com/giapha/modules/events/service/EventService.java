package com.giapha.modules.events.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.common.web.PageResponse;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.api.FamilyQuery;
import com.giapha.modules.genealogy.api.PersonQuery;
import com.giapha.modules.events.dto.DateConversionResponse;
import com.giapha.modules.events.dto.EventRequest;
import com.giapha.modules.events.dto.EventResponse;
import com.giapha.modules.events.entity.Event;
import com.giapha.modules.events.entity.EventType;
import com.giapha.modules.events.repository.EventRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sự kiện dòng họ (FR-54). */
@Service
public class EventService {

    private static final ZoneOffset VIETNAM = ZoneOffset.ofHours(7);
    private static final Set<String> SORTABLE = Set.of("startAt", "createdAt", "title");

    private final EventRepository events;
    private final PermissionGuard guard;
    private final AuditLogger auditLogger;
    private final UserQuery userQuery;
    private final CalendarService calendar;
    private final MembershipQuery membershipQuery;
    private final BranchQuery branchQuery;
    private final PersonQuery personQuery;
    private final FamilyQuery familyQuery;

    public EventService(EventRepository events, PermissionGuard guard, AuditLogger auditLogger,
                        UserQuery userQuery, CalendarService calendar,
                        MembershipQuery membershipQuery, BranchQuery branchQuery,
                        PersonQuery personQuery, FamilyQuery familyQuery) {
        this.events = events;
        this.guard = guard;
        this.auditLogger = auditLogger;
        this.userQuery = userQuery;
        this.calendar = calendar;
        this.membershipQuery = membershipQuery;
        this.branchQuery = branchQuery;
        this.personQuery = personQuery;
        this.familyQuery = familyQuery;
    }

    @Transactional(readOnly = true)
    public PageResponse<EventResponse> list(EventType type, UUID requestedFamilyId, int page, int size, String sort) {
        UUID familyId = resolveFamilyId(requestedFamilyId);
        PageRequest request = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), toSort(sort));
        Page<Event> found = events.search(familyId, type, request);
        Map<UUID, String> names = userQuery.getFullNames(found.getContent().stream()
                .map(Event::getCreatedBy).filter(Objects::nonNull).collect(Collectors.toSet()));
        return PageResponse.of(found.map(event -> toResponse(event, names)));
    }

    @Transactional(readOnly = true)
    public EventResponse get(UUID id) {
        Event event = find(id);
        guard.requireMember(event.getFamilyId());
        if (event.getHiddenAt() != null) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
        return toResponse(event);
    }

    @Transactional
    public EventResponse create(EventRequest request, UUID requestedFamilyId) {
        UUID familyId = resolveFamilyId(requestedFamilyId);
        Event event = new Event(familyId);
        apply(event, request);
        save(event);
        auditLogger.log(AuditAction.EVENT_CREATED, "EVENT", event.getId(), familyId, null);
        return toResponse(event);
    }

    @Transactional
    public EventResponse update(UUID id, EventRequest request) {
        Event event = lock(id);
        requireEditor(event);
        if (event.getHiddenAt() != null) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
        if (!CurrentUser.require().userId().equals(event.getCreatedBy())
                && !Objects.equals(event.getBranchId(), request.branchId())) {
            guard.requireManager(event.getFamilyId(), request.branchId());
        }
        apply(event, request);
        save(event);
        auditLogger.log(AuditAction.EVENT_UPDATED, "EVENT", event.getId(), event.getFamilyId(), null);
        return toResponse(event);
    }

    @Transactional
    public void delete(UUID id) {
        Event event = lock(id);
        requireEditor(event);
        event.softDelete();
        auditLogger.log(AuditAction.EVENT_DELETED, "EVENT", event.getId(), event.getFamilyId(), null);
    }

    /** Quản trị viên chọn dòng họ bằng familyId; người khác luôn lấy theo tài khoản. */
    private UUID resolveFamilyId(UUID requestedFamilyId) {
        AuthenticatedUser user = CurrentUser.require();
        if (user.isSystemAdmin()) {
            if (requestedFamilyId == null) {
                throw ApiException.invalidField("familyId", "Quản trị viên cần chọn dòng họ");
            }
            return familyQuery.getFamily(requestedFamilyId).id();
        }
        MembershipView membership = membershipQuery.getMembership(user.userId());
        if (membership == null || membership.familyId() == null) {
            throw new ApiException(ErrorCode.PERM_002);
        }
        guard.requireMember(membership.familyId());
        return membership.familyId();
    }

    /** Đọc theo id rồi kiểm tra quyền theo dòng họ của chính bản ghi (SRS-06). */
    private Event find(UUID id) {
        return events.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private Event lock(UUID id) {
        return events.findActiveForUpdate(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    /** Người tạo, Trưởng chi quản lý phạm vi đó hoặc Trưởng họ được sửa, xóa (FR-54). */
    private void requireEditor(Event event) {
        guard.requireMember(event.getFamilyId());
        if (!CurrentUser.require().userId().equals(event.getCreatedBy())) {
            guard.requireManager(event.getFamilyId(), event.getBranchId());
        }
    }

    private void apply(Event event, EventRequest request) {
        Instant startAt = request.startAt().truncatedTo(ChronoUnit.SECONDS);
        Instant endAt = request.endAt() == null ? null : request.endAt().truncatedTo(ChronoUnit.SECONDS);
        if (endAt != null && !endAt.isAfter(startAt)) {
            throw ApiException.invalidField("endAt", "Thời gian kết thúc phải sau thời gian bắt đầu");
        }
        if (request.branchId() != null && !request.branchId().equals(event.getBranchId())
                && !branchQuery.getBranch(request.branchId()).familyId().equals(event.getFamilyId())) {
            throw ApiException.invalidField("branchId", "Chi họ không thuộc dòng họ này");
        }
        int lunarYear = lunarYear("startAt", startAt);
        if (endAt != null) {
            lunarYear("endAt", endAt);
        }
        boolean anniversary = request.eventType() == EventType.ANNIVERSARY;
        if (anniversary && request.memorialPersonId() == null) {
            throw ApiException.invalidField("memorialPersonId", "Chọn người được giỗ");
        }
        UUID personId = request.memorialPersonId();
        if (anniversary && !personId.equals(event.getMemorialPersonId())) {
            PersonQuery.PersonView person = personQuery.getPerson(personId);
            // getPerson cho Quản trị viên đọc mọi họ, nên phải so dòng họ ở đây
            if (!person.familyId().equals(event.getFamilyId())) {
                throw ApiException.invalidField("memorialPersonId", "Người này không thuộc dòng họ");
            }
            if (!Boolean.TRUE.equals(person.isDeceased())) {
                throw ApiException.invalidField("memorialPersonId", "Chọn người đã mất");
            }
        }
        event.update(request.eventType(), request.branchId(),
                anniversary ? request.memorialPersonId() : null,
                anniversary ? (short) lunarYear : null,
                request.title().strip(), request.description(), startAt, endAt,
                request.location());
    }

    private void save(Event event) {
        try {
            events.saveAndFlush(event);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Người này đã có sự kiện giỗ trong năm");
        }
    }

    private static Sort toSort(String sort) {
        String[] part = sort == null ? new String[0] : sort.split(",");
        if (part.length == 0 || !SORTABLE.contains(part[0])) {
            return Sort.by("startAt").ascending().and(Sort.by("id"));
        }
        boolean descending = part.length > 1 && part[1].equalsIgnoreCase("desc");
        return Sort.by(descending ? Sort.Direction.DESC : Sort.Direction.ASC, part[0]).and(Sort.by("id"));
    }

    private int lunarYear(String field, Instant instant) {
        try {
            return calendar.toLunar(vietnamDate(instant)).year();
        } catch (ApiException ex) {
            throw ApiException.invalidField(field, "Chỉ nhận thời gian từ Tết 1800 đến hết năm âm 2199");
        }
    }

    private static LocalDate vietnamDate(Instant instant) {
        return instant.atOffset(VIETNAM).toLocalDate();
    }

    private EventResponse toResponse(Event event) {
        UUID creator = event.getCreatedBy();
        return toResponse(event, creator == null ? Map.of() : userQuery.getFullNames(Set.of(creator)));
    }

    private EventResponse toResponse(Event event, Map<UUID, String> names) {
        UUID creator = event.getCreatedBy();
        return new EventResponse(event.getId(), event.getEventType(), event.getTitle(), event.getDescription(),
                event.getStartAt(), event.getEndAt(), event.getLocation(), event.getBranchId(),
                DateConversionResponse.Lunar.of(calendar.toLunar(vietnamDate(event.getStartAt()))),
                event.getMemorialPersonId(), event.getAnniversaryYear(), creator,
                creator == null ? null : names.get(creator),
                new EventResponse.RsvpCounts(0, 0, 0), null, 0);
    }
}

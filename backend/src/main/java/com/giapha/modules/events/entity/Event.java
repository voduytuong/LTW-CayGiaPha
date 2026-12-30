package com.giapha.modules.events.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Bảng event. Cột sinh anniversary_key do MySQL tính nên không ánh xạ. */
@Entity
@Table(name = "event")
public class Event extends BaseEntity {

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "branch_id")
    private UUID branchId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "event_type", nullable = false, length = 20)
    private EventType eventType;

    @Column(name = "memorial_person_id")
    private UUID memorialPersonId;

    @Column(name = "anniversary_year")
    private Short anniversaryYear;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at")
    private Instant endAt;

    @Column(name = "location")
    private String location;

    @Column(name = "hidden_at")
    private Instant hiddenAt;

    protected Event() {
    }

    public Event(UUID familyId) {
        this.familyId = familyId;
    }

    public void update(EventType type, UUID branch, UUID memorialPerson, Short lunarYear,
                       String newTitle, String newDescription, Instant start, Instant end, String place) {
        this.eventType = type;
        this.branchId = branch;
        this.memorialPersonId = memorialPerson;
        this.anniversaryYear = lunarYear;
        this.title = newTitle;
        this.description = newDescription;
        this.startAt = start;
        this.endAt = end;
        this.location = place;
    }

    public UUID getFamilyId() { return familyId; }
    public UUID getBranchId() { return branchId; }
    public EventType getEventType() { return eventType; }
    public UUID getMemorialPersonId() { return memorialPersonId; }
    public Short getAnniversaryYear() { return anniversaryYear; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public String getLocation() { return location; }
    public Instant getHiddenAt() { return hiddenAt; }
}

package com.giapha.modules.events.dto;

import com.giapha.modules.events.entity.EventType;
import java.time.Instant;
import java.util.UUID;

/** Đủ trường của schema Event. Phần tham dự để 0 hoặc null cho tới tuần 3, tuần 4. */
public record EventResponse(
        UUID id, EventType eventType, String title, String description, Instant startAt, Instant endAt,
        String location, UUID branchId, DateConversionResponse.Lunar lunarDate, UUID memorialPersonId,
        Short anniversaryYear, UUID createdBy, String createdByName, RsvpCounts rsvpCounts,
        String myRsvp, int checkedInCount) {

    public record RsvpCounts(int attending, int notAttending, int maybe) {
    }
}

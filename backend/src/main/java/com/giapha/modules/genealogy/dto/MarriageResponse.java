package com.giapha.modules.genealogy.dto;

import com.giapha.modules.genealogy.entity.Marriage;
import java.time.LocalDate;
import java.util.UUID;

public record MarriageResponse(UUID id, UUID person1Id, UUID person2Id, String status,
                               LocalDate startDate, LocalDate endDate) {
    public static MarriageResponse from(Marriage marriage) {
        return new MarriageResponse(marriage.getId(), marriage.getPerson1Id(), marriage.getPerson2Id(),
                marriage.getStatus().name(), marriage.getStartDate(), marriage.getEndDate());
    }
}
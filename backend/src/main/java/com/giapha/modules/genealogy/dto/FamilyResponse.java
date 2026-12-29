package com.giapha.modules.genealogy.dto;

import com.giapha.modules.genealogy.entity.Family;
import java.time.Instant;
import java.util.UUID;

public record FamilyResponse(UUID id, String name, String description, Instant createdAt, Instant updatedAt) {

    public static FamilyResponse of(Family family) {
        return new FamilyResponse(family.getId(), family.getName(), family.getDescription(),
                family.getCreatedAt(), family.getUpdatedAt());
    }
}

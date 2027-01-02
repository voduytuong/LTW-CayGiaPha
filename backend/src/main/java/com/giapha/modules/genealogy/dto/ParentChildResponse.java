package com.giapha.modules.genealogy.dto;

import com.giapha.modules.genealogy.entity.ParentChild;
import java.util.UUID;

public record ParentChildResponse(UUID id, UUID parentId, UUID childId, String parentRole, String kind) {
    public static ParentChildResponse from(ParentChild relation) {
        return new ParentChildResponse(relation.getId(), relation.getParentId(), relation.getChildId(),
                relation.getParentRole().name(), relation.getKind().name());
    }
}

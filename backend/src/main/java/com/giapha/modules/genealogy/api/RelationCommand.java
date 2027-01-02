package com.giapha.modules.genealogy.api;

import com.giapha.modules.genealogy.entity.ParentChildKind;
import com.giapha.modules.genealogy.entity.ParentRole;
import java.time.LocalDate;
import java.util.UUID;

/** Các thao tác quan hệ dùng chung trong luồng thêm người thân trên cây. */
public interface RelationCommand {

    UUID linkParent(UUID familyId, UUID parentId, UUID childId, ParentRole role, ParentChildKind kind);

    MarriageView createMarriage(UUID familyId, UUID person1Id, UUID person2Id, LocalDate startDate);

    int generationOf(UUID personId);

    record MarriageView(UUID id, UUID person1Id, UUID person2Id, String status,
                        LocalDate startDate, LocalDate endDate) {}
}
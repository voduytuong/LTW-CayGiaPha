package com.giapha.modules.genealogy.api;

import java.util.Set;
import java.util.UUID;

/** Đọc chi họ từ module khác. */
public interface BranchQuery {

    /** Ném NOT_FOUND_001 khi chi không tồn tại hoặc đã xóa. */
    BranchView getBranch(UUID branchId);

    /** Mã của chi này và mọi chi con, cháu của nó. */
    Set<UUID> getSubtreeIds(UUID branchId);

    record BranchView(UUID id, UUID familyId, String name, UUID parentBranchId,
                      UUID originPersonId, UUID headPersonId) {
    }
}

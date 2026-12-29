package com.giapha.modules.genealogy.dto;

import java.time.Instant;
import java.util.UUID;

public record BranchResponse(UUID id, UUID familyId, String name, UUID parentBranchId, UUID originPersonId,
                             UUID headPersonId, String description, Instant createdAt, Instant updatedAt,
                             String originPersonName, String headPersonName, boolean headHasAccount,
                             long memberCount) {
}

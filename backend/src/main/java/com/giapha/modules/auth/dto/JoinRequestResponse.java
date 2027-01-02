package com.giapha.modules.auth.dto;

import java.time.Instant;
import java.util.UUID;

public record JoinRequestResponse(UUID id, UUID userId, UUID familyId, String familyName, UUID branchId,
                                  String branchName, String role, String status, String message,
                                  String rejectReason, Instant createdAt) {
}

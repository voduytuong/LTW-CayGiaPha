package com.giapha.modules.auth.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record JoinRequestSummaryResponse(UUID id, UUID userId, UUID familyId, String familyName, UUID branchId,
                                         String branchName, String role, String status, String message,
                                         String rejectReason, Instant createdAt, Applicant applicant) {

    public record Applicant(String fullName, String email, LocalDate dateOfBirth) {
    }
}

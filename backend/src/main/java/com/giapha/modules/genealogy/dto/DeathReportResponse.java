package com.giapha.modules.genealogy.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record DeathReportResponse(UUID id, UUID personId, Instant createdAt, String status, LocalDate deathDate) {}
package com.giapha.modules.genealogy.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public record MarriageRequest(
        @NotNull(message = "Cần chọn người thứ nhất") UUID person1Id,
        @NotNull(message = "Cần chọn người thứ hai") UUID person2Id,
        LocalDate startDate) {

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được phép trong quan hệ hôn nhân");
    }
}
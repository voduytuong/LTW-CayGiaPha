package com.giapha.modules.genealogy.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record DivorceRequest(
        @NotNull(message = "Cần chọn trạng thái")
        @Pattern(regexp = "DIVORCED", message = "Trạng thái chỉ được là DIVORCED") String status,
        LocalDate endDate) {

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được phép trong yêu cầu ly hôn");
    }
}

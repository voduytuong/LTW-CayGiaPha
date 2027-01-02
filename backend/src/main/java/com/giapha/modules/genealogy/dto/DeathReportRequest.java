package com.giapha.modules.genealogy.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.giapha.modules.genealogy.dto.PersonRequest.Lunar;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import java.time.LocalDate;

public record DeathReportRequest(LocalDate deathDate, @Valid Lunar deathLunarDate) {

    @AssertTrue(message = "Chọn ngày mất dương lịch hoặc âm lịch")
    public boolean isOneDateChoice() {
        return (deathDate == null) != (deathLunarDate == null);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được phép khi báo mất");
    }
}
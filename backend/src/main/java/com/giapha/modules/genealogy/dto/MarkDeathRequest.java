package com.giapha.modules.genealogy.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.giapha.modules.genealogy.dto.PersonRequest.Lunar;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

public record MarkDeathRequest(
        LocalDate deathDate,
        @Valid Lunar deathLunarDate,
        @Valid Anniversary anniversary,
        LocalTime deathTime,
        @Size(max = 255, message = "Nơi an táng tối đa 255 ký tự") String burialPlace) {

    public record Anniversary(
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Min(1)
            @jakarta.validation.constraints.Max(30) Integer deathLunarDay,
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Min(1)
            @jakarta.validation.constraints.Max(12) Integer deathLunarMonth,
            @jakarta.validation.constraints.NotNull Boolean deathLunarLeap) {}

    @AssertTrue(message = "Chọn đúng một ngày mất hoặc ngày giỗ âm")
    public boolean isOneDateChoice() {
        int choices = (deathDate == null ? 0 : 1)
                + (deathLunarDate == null ? 0 : 1)
                + (anniversary == null ? 0 : 1);
        return choices == 1;
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được phép khi đánh dấu đã mất");
    }
}
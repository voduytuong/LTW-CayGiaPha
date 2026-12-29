package com.giapha.modules.genealogy.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.UUID;

public record PersonRequest(
        @NotBlank(message = "Cần nhập họ và tên")
        @Size(max = 150, message = "Họ và tên tối đa 150 ký tự") String fullName,
        @NotNull(message = "Cần chọn giới tính")
        @Pattern(regexp = "MALE|FEMALE|OTHER", message = "Giới tính không hợp lệ") String gender,
        LocalDate birthDate, @Valid Lunar birthLunarDate, Integer birthYear,
        @Size(max = 255, message = "Nơi sinh tối đa 255 ký tự") String birthplace,
        @Size(max = 100, message = "Tỉnh thành tối đa 100 ký tự") String currentProvince,
        @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String currentAddress,
        UUID branchId, UUID avatarMediaId,
        @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự") String note, Boolean isDeceased) {

    public record Lunar(
            @NotNull(message = "Thiếu ngày âm") @Min(value = 1, message = "Ngày âm từ 1 đến 30")
            @Max(value = 30, message = "Ngày âm từ 1 đến 30") Integer day,
            @NotNull(message = "Thiếu tháng âm") @Min(value = 1, message = "Tháng âm từ 1 đến 12")
            @Max(value = 12, message = "Tháng âm từ 1 đến 12") Integer month,
            @NotNull(message = "Thiếu năm âm") @Min(value = 1800, message = "Năm âm từ 1800 đến 2199")
            @Max(value = 2199, message = "Năm âm từ 1800 đến 2199") Integer year,
            @NotNull(message = "Cần xác định tháng nhuận") Boolean leap) {

        @JsonAnySetter
        public void rejectUnknown(String field, Object value) {
            throw new IllegalArgumentException("Trường không được phép trong ngày âm");
        }
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được phép trong hồ sơ");
    }
}

package com.giapha.modules.directory.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EducationProfileRequest(
        @NotBlank(message = "Cần nhập trường học")
        @Size(max = 255, message = "Trường học tối đa 255 ký tự") String school,
        @Size(max = 150, message = "Chuyên ngành tối đa 150 ký tự") String major,
        @Size(max = 100, message = "Bằng cấp tối đa 100 ký tự") String degree,
        @Min(value = 1, message = "Năm tốt nghiệp phải dương")
        @Max(value = 32767, message = "Năm tốt nghiệp vượt giới hạn lưu trữ")
        Integer graduationYear) {

    @JsonAnySetter
    public void rejectUnknown(String fieldName, Object value) {
        throw new IllegalArgumentException("Trường không được phép trong hồ sơ học vấn");
    }
}
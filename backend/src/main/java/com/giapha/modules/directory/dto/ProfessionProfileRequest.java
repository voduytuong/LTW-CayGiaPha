package com.giapha.modules.directory.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProfessionProfileRequest(
        @NotBlank(message = "Cần nhập nghề nghiệp")
        @Size(max = 150, message = "Nghề nghiệp tối đa 150 ký tự") String profession,
        @Size(max = 150, message = "Chức danh tối đa 150 ký tự") String jobTitle,
        @Size(max = 255, message = "Nơi làm việc tối đa 255 ký tự") String workplace,
        @Size(max = 150, message = "Lĩnh vực tối đa 150 ký tự") String field) {

    @JsonAnySetter
    public void rejectUnknown(String fieldName, Object value) {
        throw new IllegalArgumentException("Trường không được phép trong hồ sơ nghề nghiệp");
    }
}
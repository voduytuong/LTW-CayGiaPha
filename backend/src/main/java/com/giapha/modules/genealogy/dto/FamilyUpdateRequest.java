package com.giapha.modules.genealogy.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record FamilyUpdateRequest(
        @Pattern(regexp = "(?s).*\\S.*", message = "Nhập tên dòng họ")
        @Size(max = 150, message = "Tên dòng họ tối đa 150 ký tự")
        String name,
        @Size(max = 2000, message = "Mô tả tối đa 2000 ký tự")
        String description) {
}

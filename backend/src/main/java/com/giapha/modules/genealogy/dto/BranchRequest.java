package com.giapha.modules.genealogy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record BranchRequest(
        @NotBlank(message = "Nhập tên chi")
        @Size(max = 150, message = "Tên chi tối đa 150 ký tự")
        String name,
        UUID parentBranchId,
        UUID originPersonId,
        UUID headPersonId,
        @Size(max = 2000, message = "Mô tả tối đa 2000 ký tự")
        String description) {
}

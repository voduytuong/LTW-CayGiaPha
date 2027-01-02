package com.giapha.modules.genealogy.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.giapha.modules.genealogy.entity.ParentChildKind;
import com.giapha.modules.genealogy.entity.ParentRole;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record LinkParentRequest(
        @NotNull(message = "Cần chọn hồ sơ cha hoặc mẹ") UUID parentId,
        @NotNull(message = "Cần chọn vai trò cha hoặc mẹ") ParentRole parentRole,
        ParentChildKind kind) {

    public LinkParentRequest {
        if (kind == null) kind = ParentChildKind.BIOLOGICAL;
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được phép trong quan hệ cha mẹ - con");
    }
}
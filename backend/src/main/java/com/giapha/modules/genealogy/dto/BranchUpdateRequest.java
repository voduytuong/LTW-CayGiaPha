package com.giapha.modules.genealogy.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Là lớp thường để phân biệt "không gửi" (giữ nguyên) với "gửi null" (bỏ chi cha, trưởng chi, mô tả). */
public class BranchUpdateRequest {

    @Pattern(regexp = "(?s).*\\S.*", message = "Nhập tên chi")
    @Size(max = 150, message = "Tên chi tối đa 150 ký tự")
    private String name;

    @Size(max = 2000, message = "Mô tả tối đa 2000 ký tự")
    private String description;

    private UUID parentBranchId;
    private UUID headPersonId;
    private boolean parentBranchIdSet;
    private boolean headPersonIdSet;
    private boolean descriptionSet;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
        this.descriptionSet = true;
    }

    public UUID getParentBranchId() {
        return parentBranchId;
    }

    public void setParentBranchId(UUID parentBranchId) {
        this.parentBranchId = parentBranchId;
        this.parentBranchIdSet = true;
    }

    public UUID getHeadPersonId() {
        return headPersonId;
    }

    public void setHeadPersonId(UUID headPersonId) {
        this.headPersonId = headPersonId;
        this.headPersonIdSet = true;
    }

    public boolean isParentBranchIdSet() {
        return parentBranchIdSet;
    }

    public boolean isHeadPersonIdSet() {
        return headPersonIdSet;
    }

    public boolean isDescriptionSet() {
        return descriptionSet;
    }
}

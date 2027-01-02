package com.giapha.modules.genealogy.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/** PUT thay thế thông tin cá nhân. Riêng chi chỉ thay đổi khi có khóa branchId. */
public class PersonUpdateRequest {
    @JsonProperty @NotBlank(message = "Cần nhập họ và tên")
    @Size(max = 150, message = "Họ và tên tối đa 150 ký tự")
    private String fullName;
    @JsonProperty @NotNull(message = "Cần chọn giới tính")
    @Pattern(regexp = "MALE|FEMALE|OTHER", message = "Giới tính không hợp lệ")
    private String gender;
    @JsonProperty private LocalDate birthDate;
    @JsonProperty @Valid private PersonRequest.Lunar birthLunarDate;
    @JsonProperty private Integer birthYear;
    @JsonProperty @Size(max = 255, message = "Nơi sinh tối đa 255 ký tự")
    private String birthplace;
    @JsonProperty @Size(max = 100, message = "Tỉnh thành tối đa 100 ký tự")
    private String currentProvince;
    @JsonProperty @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự")
    private String currentAddress;
    @JsonProperty private UUID avatarMediaId;
    private boolean avatarMediaIdSet;
    @JsonProperty @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự")
    private String note;
    private UUID branchId;
    private boolean branchIdSet;

    @JsonSetter("avatarMediaId")
    public void setAvatarMediaId(UUID value) {
        avatarMediaId = value;
        avatarMediaIdSet = true;
    }

    public boolean avatarMediaIdSet() {
        return avatarMediaIdSet;
    }

    @JsonSetter("branchId")
    public void setBranchId(UUID value) {
        branchId = value;
        branchIdSet = true;
    }

    public PersonRequest resolve(UUID currentBranch) {
        return new PersonRequest(fullName, gender, birthDate, birthLunarDate, birthYear, birthplace,
                currentProvince, currentAddress, branchIdSet ? branchId : currentBranch, avatarMediaId, note, null);
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Trường không được phép khi sửa hồ sơ");
    }
}

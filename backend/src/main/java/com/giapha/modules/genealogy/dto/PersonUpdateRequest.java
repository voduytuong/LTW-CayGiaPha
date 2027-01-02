package com.giapha.modules.genealogy.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/** PUT thay thế thông tin cá nhân. Riêng chi chỉ thay đổi khi có khóa branchId. */
public class PersonUpdateRequest {
    @JsonProperty
    @Size(max = 150, message = "Họ và tên tối đa 150 ký tự")
    private String fullName;
    @JsonProperty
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
    @JsonProperty @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự")
    private String note;
    private UUID branchId;
    private boolean branchIdSet;
    private Boolean isDeceased;
    private boolean isDeceasedSet;
    private LocalDate deathDate;
    private boolean deathDateSet;

    @JsonSetter("branchId")
    public void setBranchId(UUID value) {
        branchId = value;
        branchIdSet = true;
    }

    @JsonSetter("isDeceased")
    public void setIsDeceased(Boolean value) {
        isDeceased = value;
        isDeceasedSet = true;
    }

    @JsonSetter("deathDate")
    public void setDeathDate(LocalDate value) {
        deathDate = value;
        deathDateSet = true;
    }

    @AssertTrue(message = "Cần nhập hồ sơ đầy đủ hoặc gửi đúng cặp trường gỡ đánh dấu mất")
    public boolean isValidRequestShape() {
        if (isDeceasedSet || deathDateSet) {
            return isDeceasedSet && Boolean.FALSE.equals(isDeceased) && deathDateSet && deathDate == null
                    && fullName == null && gender == null && birthDate == null && birthLunarDate == null
                    && birthYear == null && birthplace == null && currentProvince == null
                    && currentAddress == null && avatarMediaId == null && note == null && !branchIdSet;
        }
        return fullName != null && !fullName.isBlank() && gender != null;
    }

    public boolean isClearDeathRequest() {
        return isDeceasedSet || deathDateSet;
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

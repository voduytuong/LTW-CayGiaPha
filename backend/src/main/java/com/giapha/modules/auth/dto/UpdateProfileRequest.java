package com.giapha.modules.auth.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** Chỉ gửi trường cần sửa. Họ tên, ngày sinh null thì giữ nguyên; số điện thoại null hoặc rỗng thì xóa. */
public class UpdateProfileRequest {

    @Pattern(regexp = "(?s).*\\S.*", message = "Bạn chưa nhập họ tên")
    @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
    private String fullName;

    @Size(max = 20, message = "Số điện thoại tối đa 20 ký tự")
    private String phone;

    @AccountBirthDate(message = "Ngày sinh phải đủ 16 tuổi trở lên")
    private LocalDate dateOfBirth;

    private final Map<String, String> unsupportedFields = new LinkedHashMap<>();

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName == null ? null : fullName.strip();
    }

    /** Null là không gửi, chuỗi rỗng là xóa số điện thoại. */
    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone == null ? "" : phone.strip();
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    /** Trường ngoài hợp đồng bị từ chối thay vì bỏ qua, để người gọi không tưởng là đã đổi được email. */
    @JsonAnySetter
    void rejectField(String name, Object ignored) {
        unsupportedFields.put(name, "email".equals(name)
                ? "Email không đổi được ở phiên bản này" : "Không sửa được trường này");
    }

    /** "Tên trường: câu báo" của những trường không sửa được mà vẫn gửi lên. */
    public Map<String, String> unsupportedFields() {
        return unsupportedFields;
    }

    public boolean isEmpty() {
        return fullName == null && phone == null && dateOfBirth == null;
    }
}

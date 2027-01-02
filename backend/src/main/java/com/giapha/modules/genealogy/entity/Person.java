package com.giapha.modules.genealogy.entity;

import com.giapha.common.audit.BaseEntity;
import com.giapha.common.util.TextNormalizer;
import com.giapha.modules.genealogy.dto.MarkDeathRequest.Anniversary;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "person")
public class Person extends BaseEntity {
    @Column(nullable = false, updatable = false)
    private UUID familyId;
    private UUID branchId;
    @Column(nullable = false, length = 150)
    private String fullName;
    @Column(nullable = false, length = 150)
    private String searchName;
    @Column(nullable = false, length = 10)
    private String gender;
    private LocalDate birthDate;
    private Short birthYear;

    // Chỉ để lọc đúng quyền trước khi phân trang, không tạo thêm cột trong V2. Năm dưới 1000 tính như năm 1000,
    // vì str_to_date đọc năm 2 chữ số thành 20xx.
    @org.hibernate.annotations.Formula("date_add(coalesce(birth_date, str_to_date(concat(greatest(birth_year, 1000), '-12-31'), '%Y-%m-%d')), interval 16 year)")
    private LocalDate sixteenthBirthday;
    private String birthplace;
    @Column(length = 100)
    private String currentProvince;
    private String currentAddress;
    @Column(name = "is_deceased", nullable = false)
    private boolean deceased;
    private LocalDate deathDate;
    private LocalTime deathTime;
    private String burialPlace;
    private Byte deathLunarDay;
    private Byte deathLunarMonth;
    private boolean deathLunarLeap;
    private boolean holdAnniversary;
    private UUID avatarMediaId;
    private UUID userId;
    @Column(columnDefinition = "text")
    private String note;

    protected Person() {}

    public Person(UUID familyId, boolean deceased) {
        this.familyId = familyId;
        this.deceased = deceased;
    }

    public void edit(String name, String gender, LocalDate birth, Integer year, String birthplace,
                     String province, String address, UUID branchId, UUID avatar, String note) {
        this.fullName = name.strip();
        this.searchName = TextNormalizer.toSearchName(fullName);
        this.gender = gender;
        this.birthDate = birth;
        this.birthYear = year == null ? null : year.shortValue();
        this.birthplace = birthplace;
        this.currentProvince = province;
        this.currentAddress = address;
        this.branchId = branchId;
        this.avatarMediaId = avatar;
        this.note = note;
    }

    public UUID getFamilyId() { return familyId; }
    public UUID getBranchId() { return branchId; }
    public UUID getUserId() { return userId; }
    public String getFullName() { return fullName; }
    public String getGender() { return gender; }
    public LocalDate getBirthDate() { return birthDate; }
    public Integer getBirthYear() {
        if (birthDate != null) return birthDate.getYear();
        return birthYear == null ? null : birthYear.intValue();
    }
    public String getBirthplace() { return birthplace; }
    public String getCurrentProvince() { return currentProvince; }
    public String getCurrentAddress() { return currentAddress; }
    public boolean isDeceased() { return deceased; }
    public LocalDate getDeathDate() { return deathDate; }
    public LocalTime getDeathTime() { return deathTime; }
    public String getBurialPlace() { return burialPlace; }
    public Byte getDeathLunarDay() { return deathLunarDay; }
    public Byte getDeathLunarMonth() { return deathLunarMonth; }
    public boolean isDeathLunarLeap() { return deathLunarLeap; }
    public boolean isHoldAnniversary() { return holdAnniversary; }
    public UUID getAvatarMediaId() { return avatarMediaId; }
    public String getNote() { return note; }

    public void markDeceased(LocalDate date, LocalTime time, String place, Anniversary anniversary) {
        this.deceased = true;
        this.deathDate = date;
        this.deathTime = time;
        this.burialPlace = place;
        this.deathLunarDay = anniversary == null ? null : anniversary.deathLunarDay().byteValue();
        this.deathLunarMonth = anniversary == null ? null : anniversary.deathLunarMonth().byteValue();
        this.deathLunarLeap = anniversary != null && anniversary.deathLunarLeap();
    }

    public void clearDeathMark() {
        this.deceased = false;
        this.deathDate = null;
        this.deathTime = null;
        this.burialPlace = null;
        this.deathLunarDay = null;
        this.deathLunarMonth = null;
        this.deathLunarLeap = false;
        this.holdAnniversary = false;
    }
}

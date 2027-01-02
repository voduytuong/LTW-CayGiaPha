package com.giapha.modules.directory.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "education_profile")
public class EducationProfile extends BaseEntity {
    @Column(nullable = false, updatable = false)
    private UUID familyId;
    @Column(nullable = false, updatable = false)
    private UUID personId;
    @Column(nullable = false, length = 255)
    private String school;
    @Column(length = 150)
    private String major;
    @Column(length = 100)
    private String degree;
    @Column(name = "graduation_year")
    private Short graduationYear;

    protected EducationProfile() {}

    public EducationProfile(UUID familyId, UUID personId, String school, String major,
                            String degree, Integer graduationYear) {
        this.familyId = familyId;
        this.personId = personId;
        replace(school, major, degree, graduationYear);
    }

    public void replace(String school, String major, String degree, Integer graduationYear) {
        this.school = school.strip();
        this.major = clean(major);
        this.degree = clean(degree);
        this.graduationYear = graduationYear == null ? null : graduationYear.shortValue();
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public UUID getFamilyId() { return familyId; }
    public UUID getPersonId() { return personId; }
    public String getSchool() { return school; }
    public String getMajor() { return major; }
    public String getDegree() { return degree; }
    public Integer getGraduationYear() {
        return graduationYear == null ? null : graduationYear.intValue();
    }
}
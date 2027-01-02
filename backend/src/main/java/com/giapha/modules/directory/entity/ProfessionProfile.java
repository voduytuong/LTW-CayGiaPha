package com.giapha.modules.directory.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "profession_profile")
public class ProfessionProfile extends BaseEntity {
    @Column(nullable = false, updatable = false)
    private UUID familyId;
    @Column(nullable = false, updatable = false)
    private UUID personId;
    @Column(nullable = false, length = 150)
    private String profession;
    @Column(length = 150)
    private String jobTitle;
    @Column(length = 255)
    private String workplace;
    @Column(length = 150)
    private String field;

    protected ProfessionProfile() {}

    public ProfessionProfile(UUID familyId, UUID personId, String profession, String jobTitle,
                             String workplace, String field) {
        this.familyId = familyId;
        this.personId = personId;
        replace(profession, jobTitle, workplace, field);
    }

    public void replace(String profession, String jobTitle, String workplace, String field) {
        this.profession = profession.strip();
        this.jobTitle = clean(jobTitle);
        this.workplace = clean(workplace);
        this.field = clean(field);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public UUID getFamilyId() { return familyId; }
    public UUID getPersonId() { return personId; }
    public String getProfession() { return profession; }
    public String getJobTitle() { return jobTitle; }
    public String getWorkplace() { return workplace; }
    public String getField() { return field; }
}
package com.giapha.modules.genealogy.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "branch")
public class Branch extends BaseEntity {

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "parent_branch_id")
    private UUID parentBranchId;

    @Column(name = "origin_person_id")
    private UUID originPersonId;

    @Column(name = "head_person_id")
    private UUID headPersonId;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    protected Branch() {
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public String getName() {
        return name;
    }

    public UUID getParentBranchId() {
        return parentBranchId;
    }

    public UUID getOriginPersonId() {
        return originPersonId;
    }

    public UUID getHeadPersonId() {
        return headPersonId;
    }
}

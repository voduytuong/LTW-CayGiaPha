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

    public Branch(UUID familyId, String name, UUID parentBranchId, UUID originPersonId,
                  UUID headPersonId, String description) {
        this.familyId = familyId;
        this.name = name;
        this.parentBranchId = parentBranchId;
        this.originPersonId = originPersonId;
        this.headPersonId = headPersonId;
        this.description = description;
    }

    public void rename(String name) {
        this.name = name;
    }

    public void moveTo(UUID parentBranchId) {
        this.parentBranchId = parentBranchId;
    }

    public void assignHead(UUID headPersonId) {
        this.headPersonId = headPersonId;
    }

    /** Bỏ người lập chi, người đứng đầu nếu là người này. Trả về true khi chi có thay đổi. */
    public boolean forgetPerson(UUID personId) {
        boolean origin = personId.equals(originPersonId);
        boolean head = personId.equals(headPersonId);
        if (origin) {
            originPersonId = null;
        }
        if (head) {
            headPersonId = null;
        }
        return origin || head;
    }

    public void describe(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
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

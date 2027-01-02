package com.giapha.modules.genealogy.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "parent_child")
public class ParentChild extends BaseEntity {

    @Column(name = "parent_id", nullable = false, updatable = false)
    private UUID parentId;

    @Column(name = "child_id", nullable = false, updatable = false)
    private UUID childId;

    @Enumerated(EnumType.STRING)
    @Column(name = "parent_role", nullable = false, length = 10)
    private ParentRole parentRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ParentChildKind kind;

    protected ParentChild() {}

    public ParentChild(UUID parentId, UUID childId, ParentRole parentRole, ParentChildKind kind) {
        this.parentId = parentId;
        this.childId = childId;
        this.parentRole = parentRole;
        this.kind = kind;
    }

    public UUID getParentId() { return parentId; }
    public UUID getChildId() { return childId; }
    public ParentRole getParentRole() { return parentRole; }
    public ParentChildKind getKind() { return kind; }
}
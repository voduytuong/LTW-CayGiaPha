package com.giapha.modules.genealogy.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "family")
public class Family extends BaseEntity {

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    protected Family() {
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }
}

package com.giapha.modules.genealogy.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "marriage")
public class Marriage extends BaseEntity {

    @Column(name = "person1_id", nullable = false, updatable = false)
    private UUID person1Id;

    @Column(name = "person2_id", nullable = false, updatable = false)
    private UUID person2Id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MarriageStatus status = MarriageStatus.MARRIED;

    private LocalDate startDate;
    private LocalDate endDate;

    protected Marriage() {}

    public Marriage(UUID person1Id, UUID person2Id, LocalDate startDate) {
        this.person1Id = person1Id;
        this.person2Id = person2Id;
        this.startDate = startDate;
    }

    public void divorce(LocalDate date) {
        status = MarriageStatus.DIVORCED;
        endDate = date;
    }

    public void widowed(LocalDate date) {
        status = MarriageStatus.WIDOWED;
        endDate = date;
    }

    public void restoreAfterMistakenDeath() {
        status = MarriageStatus.MARRIED;
        endDate = null;
    }

    public UUID getPerson1Id() { return person1Id; }
    public UUID getPerson2Id() { return person2Id; }
    public MarriageStatus getStatus() { return status; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
}
package com.giapha.modules.genealogy.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DeathReportRepository {
    private final JdbcTemplate jdbc;

    public DeathReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Report(UUID id, UUID familyId, UUID personId, UUID reporterId, UUID confirmerId,
                         LocalDate deathDate, String status, Instant createdAt) {}

    public boolean hasPending(UUID personId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(select 1 from death_report
                  where person_id=? and status='PENDING' and deleted_at is null)
                """, Boolean.class, personId.toString()));
    }

    public Report create(UUID id, UUID familyId, UUID personId, UUID reporterId,
                         LocalDate deathDate, Instant now) {
        Timestamp timestamp = Timestamp.from(now);
        jdbc.update("""
                insert into death_report
                  (id, family_id, person_id, reporter_id, death_date, status, created_at, updated_at,
                   created_by, updated_by)
                values (?, ?, ?, ?, ?, 'PENDING', ?, ?, ?, ?)
                """, id.toString(), familyId.toString(), personId.toString(), reporterId.toString(),
                deathDate, timestamp, timestamp, reporterId.toString(), reporterId.toString());
        return new Report(id, familyId, personId, reporterId, null, deathDate, "PENDING", now);
    }

    public Optional<Report> findForUpdate(UUID id) {
        return jdbc.query("""
                select id, family_id, person_id, reporter_id, confirmer_id, death_date, status, created_at
                from death_report where id=? and deleted_at is null for update
                """, (rs, rowNum) -> new Report(
                        UUID.fromString(rs.getString("id")),
                        UUID.fromString(rs.getString("family_id")),
                        UUID.fromString(rs.getString("person_id")),
                        UUID.fromString(rs.getString("reporter_id")),
                        rs.getString("confirmer_id") == null ? null : UUID.fromString(rs.getString("confirmer_id")),
                        rs.getDate("death_date").toLocalDate(),
                        rs.getString("status"),
                        rs.getTimestamp("created_at").toInstant()),
                id.toString()).stream().findFirst();
    }

    public Optional<Report> find(UUID id) {
        return jdbc.query("""
                select id, family_id, person_id, reporter_id, confirmer_id, death_date, status, created_at
                from death_report where id=? and deleted_at is null
                """, (rs, rowNum) -> new Report(
                        UUID.fromString(rs.getString("id")),
                        UUID.fromString(rs.getString("family_id")),
                        UUID.fromString(rs.getString("person_id")),
                        UUID.fromString(rs.getString("reporter_id")),
                        rs.getString("confirmer_id") == null ? null : UUID.fromString(rs.getString("confirmer_id")),
                        rs.getDate("death_date").toLocalDate(),
                        rs.getString("status"),
                        rs.getTimestamp("created_at").toInstant()),
                id.toString()).stream().findFirst();
    }

    public List<UUID> findDueIds(Instant cutoff, int limit) {
        return jdbc.query("""
                select id from death_report
                where status='PENDING' and deleted_at is null and created_at<=?
                order by created_at, id limit ?
                """, (rs, rowNum) -> UUID.fromString(rs.getString(1)), Timestamp.from(cutoff), limit);
    }

    public int changeStatus(UUID id, String status, UUID confirmerId, UUID actorId, Instant now) {
        return jdbc.update("""
                update death_report set status=?, confirmer_id=?, updated_at=?, updated_by=?
                where id=? and status='PENDING' and deleted_at is null
                """, status, confirmerId == null ? null : confirmerId.toString(), Timestamp.from(now),
                actorId == null ? null : actorId.toString(), id.toString());
    }

}
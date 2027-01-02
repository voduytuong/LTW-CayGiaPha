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
public class PersonDeathRepository {
    private final JdbcTemplate jdbc;

    public PersonDeathRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<UUID> personIdByUser(UUID userId) {
        return jdbc.query("""
                select id from person where user_id=? and deleted_at is null
                """, (rs, rowNum) -> UUID.fromString(rs.getString(1)), userId.toString())
                .stream().findFirst();
    }

    public boolean isBiologicalChild(UUID parentId, UUID childId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                  select 1 from parent_child r
                  join person p on p.id=r.parent_id
                  join person c on c.id=r.child_id
                  where r.parent_id=? and r.child_id=? and r.kind='BIOLOGICAL'
                    and r.deleted_at is null and p.deleted_at is null and c.deleted_at is null
                    and p.family_id=c.family_id
                )
                """, Boolean.class, parentId.toString(), childId.toString()));
    }

    public boolean canConfirm(UUID familyId, UUID targetId, UUID confirmerPersonId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                  select 1 from person target
                  join person confirmer on confirmer.id=?
                  where target.id=? and target.family_id=? and target.deleted_at is null
                    and confirmer.id<>target.id and confirmer.family_id=target.family_id
                    and confirmer.deleted_at is null and (
                      exists(
                        select 1 from parent_child r
                        where r.parent_id=target.id and r.child_id=confirmer.id and r.kind='BIOLOGICAL'
                                and r.deleted_at is null
                      )
                      or exists(
                        select 1 from marriage m
                        where m.status='MARRIED' and m.deleted_at is null
                          and ((m.person1_id=target.id and m.person2_id=confirmer.id)
                            or (m.person2_id=target.id and m.person1_id=confirmer.id))
                      )
                      or exists(
                        select 1 from parent_child target_parent
                        join parent_child sibling_parent on sibling_parent.parent_id=target_parent.parent_id
                        join person shared_parent on shared_parent.id=target_parent.parent_id
                        where target_parent.child_id=target.id and sibling_parent.child_id=confirmer.id
                          and target_parent.kind='BIOLOGICAL' and sibling_parent.kind='BIOLOGICAL'
                          and target_parent.deleted_at is null and sibling_parent.deleted_at is null
                          and shared_parent.family_id=target.family_id and shared_parent.deleted_at is null
                      )
                    )
                )
                """, Boolean.class, confirmerPersonId.toString(), targetId.toString(), familyId.toString()));
    }

    public List<UUID> eligibleConfirmerUsers(UUID familyId, UUID targetId, UUID excludedUserId) {
        return jdbc.query("""
                select distinct candidate.user_id
                from (
                  select child.user_id
                  from parent_child r join person target on target.id=r.parent_id
                  join person child on child.id=r.child_id
                  where target.id=? and target.family_id=? and r.kind='BIOLOGICAL'
                    and r.deleted_at is null and target.deleted_at is null and child.deleted_at is null
                    and child.family_id=target.family_id
                  union
                  select spouse.user_id
                  from marriage m join person target on target.id=?
                  join person spouse on spouse.id=case when m.person1_id=target.id then m.person2_id else m.person1_id end
                  where m.status='MARRIED' and m.deleted_at is null and target.family_id=?
                    and target.deleted_at is null and spouse.deleted_at is null
                    and spouse.family_id=target.family_id
                    and (m.person1_id=target.id or m.person2_id=target.id)
                  union
                  select sibling.user_id
                  from parent_child target_parent
                  join parent_child sibling_parent on sibling_parent.parent_id=target_parent.parent_id
                  join person shared_parent on shared_parent.id=target_parent.parent_id
                  join person target on target.id=target_parent.child_id
                  join person sibling on sibling.id=sibling_parent.child_id
                  where target.id=? and target.family_id=? and sibling.id<>target.id
                    and target_parent.kind='BIOLOGICAL'
                    and sibling_parent.kind='BIOLOGICAL' and target_parent.deleted_at is null
                    and sibling_parent.deleted_at is null and target.deleted_at is null and sibling.deleted_at is null
                    and shared_parent.family_id=target.family_id and sibling.family_id=target.family_id
                    and shared_parent.deleted_at is null
                ) candidate
                join member_verification mv on mv.user_id=candidate.user_id and mv.family_id=?
                  and mv.status='APPROVED' and mv.deleted_at is null
                join users u on u.id=candidate.user_id and u.status='ACTIVE' and u.deleted_at is null
                where candidate.user_id is not null and candidate.user_id<>?
                """, (rs, rowNum) -> UUID.fromString(rs.getString(1)),
                targetId.toString(), familyId.toString(),
                targetId.toString(), familyId.toString(),
                targetId.toString(), familyId.toString(),
                familyId.toString(), excludedUserId.toString());
    }

    public void markCurrentMarriagesWidowed(UUID familyId, UUID personId, LocalDate deathDate,
                                            UUID actorId, Instant updatedAt) {
        jdbc.update("""
                update marriage m
                join person first_person on first_person.id=m.person1_id
                join person second_person on second_person.id=m.person2_id
                set m.status='WIDOWED', m.end_date=?, m.updated_at=?, m.updated_by=?
                where m.status='MARRIED' and m.deleted_at is null
                  and m.person1_id<>m.person2_id and (m.person1_id=? or m.person2_id=?)
                  and first_person.family_id=? and second_person.family_id=?
                  and first_person.deleted_at is null and second_person.deleted_at is null
                """, deathDate, Timestamp.from(updatedAt), actorId.toString(),
                personId.toString(), personId.toString(), familyId.toString(), familyId.toString());
    }

    public void restoreWidowedMarriages(UUID familyId, UUID personId, LocalDate deathDate,
                                        UUID actorId, Instant updatedAt) {
        List<UUID> marriageIds = jdbc.query("""
                select m.id
                from marriage m
                join person first_person on first_person.id=m.person1_id
                join person second_person on second_person.id=m.person2_id
                where m.status='WIDOWED' and m.deleted_at is null
                  and (m.person1_id=? or m.person2_id=?)
                  and m.end_date <=> ?
                  and first_person.family_id=? and second_person.family_id=?
                  and first_person.deleted_at is null and second_person.deleted_at is null
                  and ((m.person1_id=? and second_person.is_deceased=false)
                    or (m.person2_id=? and first_person.is_deceased=false))
                  and not exists(
                    select 1 from marriage current_marriage
                    where current_marriage.status='MARRIED' and current_marriage.deleted_at is null
                      and (current_marriage.person1_id in (m.person1_id,m.person2_id)
                        or current_marriage.person2_id in (m.person1_id,m.person2_id))
                  )
                """, (rs, rowNum) -> UUID.fromString(rs.getString(1)),
                personId.toString(), personId.toString(), deathDate, familyId.toString(), familyId.toString(),
                personId.toString(), personId.toString());
        for (UUID marriageId : marriageIds) {
            jdbc.update("""
                    update marriage set status='MARRIED', end_date=null, updated_at=?, updated_by=?
                    where id=? and status='WIDOWED' and deleted_at is null
                    """, Timestamp.from(updatedAt), actorId.toString(), marriageId.toString());
        }
    }
}

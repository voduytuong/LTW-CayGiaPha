package com.giapha.modules.genealogy.repository;

import com.giapha.modules.genealogy.dto.PersonResponse.Related;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Chỉ đọc các liên kết sẵn có trong V2. Lọc cả hai đầu theo QT-44. */
@Repository
public class PersonRelations {
    private final JdbcTemplate jdbc;

    public PersonRelations(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean hasLinks(UUID personId) {
        String id = personId.toString();
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(select 1 from parent_child where deleted_at is null and (parent_id=? or child_id=?))
                    or exists(select 1 from marriage where deleted_at is null and (person1_id=? or person2_id=?))
                """, Boolean.class, id, id, id, id));
    }

    /** QT-18: chỉ so ngày nếu biết cả hai ngày, không đổi năm đơn lẻ thành ngày 01/01. */
    public boolean conflictsWithBirth(UUID family, UUID person, LocalDate date, Integer year) {
        String id = person.toString();
        int birthYear = date == null ? year : date.getYear();
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                  select 1 from parent_child r
                  join person a on a.id = r.parent_id
                  join person b on b.id = r.child_id
                  where r.deleted_at is null and a.deleted_at is null and b.deleted_at is null
                    and a.family_id = ? and b.family_id = ?
                    and ((a.id = ? and (b.birth_date <= ? or coalesce(year(b.birth_date), b.birth_year) < ?))
                      or (b.id = ? and (a.birth_date >= ? or coalesce(year(a.birth_date), a.birth_year) > ?))))
                """, Boolean.class, family.toString(), family.toString(), id, date, birthYear, id, date, birthYear));
    }

    public boolean hasPair(UUID family, UUID parentId, UUID childId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                  select 1 from parent_child r
                  join person p on p.id=r.parent_id
                  join person c on c.id=r.child_id
                  where r.parent_id=? and r.child_id=? and r.deleted_at is null
                    and p.deleted_at is null and c.deleted_at is null
                    and p.family_id=? and c.family_id=?
                )
                """, Boolean.class, parentId.toString(), childId.toString(),
                family.toString(), family.toString()));
    }

    public boolean hasBiologicalRole(UUID family, UUID childId, String role) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                  select 1 from parent_child r
                  join person p on p.id=r.parent_id
                  join person c on c.id=r.child_id
                  where r.child_id=? and r.kind='BIOLOGICAL' and r.parent_role=?
                    and r.deleted_at is null and p.deleted_at is null and c.deleted_at is null
                    and p.family_id=? and c.family_id=?
                )
                """, Boolean.class, childId.toString(), role, family.toString(), family.toString()));
    }

    /** Finds whether the proposed parent is already below the proposed child. */
    public boolean createsCycle(UUID family, UUID parentId, UUID childId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                with recursive descendants(id, depth, path) as (
                  select r.child_id, 1, cast(concat(',', r.parent_id, ',', r.child_id, ',') as char(4000))
                  from parent_child r
                  join person p on p.id=r.parent_id
                  join person c on c.id=r.child_id
                  where r.parent_id=? and r.deleted_at is null
                    and p.deleted_at is null and c.deleted_at is null
                    and p.family_id=? and c.family_id=?
                  union all
                  select r.child_id, d.depth + 1, concat(d.path, r.child_id, ',')
                  from descendants d
                  join parent_child r on r.parent_id=d.id and r.deleted_at is null
                  join person p on p.id=r.parent_id
                  join person c on c.id=r.child_id
                  where d.depth < 30 and p.deleted_at is null and c.deleted_at is null
                    and p.family_id=? and c.family_id=?
                    and locate(concat(',', r.child_id, ','), d.path)=0
                )
                select exists(select 1 from descendants where id=?)
                """, Boolean.class, childId.toString(), family.toString(), family.toString(),
                family.toString(), family.toString(), parentId.toString()));
    }

    public boolean hasCurrentMarriage(UUID family, UUID personId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                  select 1 from marriage m
                  join person a on a.id=m.person1_id
                  join person b on b.id=m.person2_id
                  where m.status='MARRIED' and m.deleted_at is null
                    and a.deleted_at is null and b.deleted_at is null
                    and a.family_id=? and b.family_id=?
                    and (m.person1_id=? or m.person2_id=?)
                )
                """, Boolean.class, family.toString(), family.toString(), personId.toString(), personId.toString()));
    }

    public UUID preferredParentBranch(UUID family, UUID childId) {
        return jdbc.query("""
                select p.branch_id
                from parent_child r
                join person p on p.id=r.parent_id
                join person c on c.id=r.child_id
                where r.child_id=? and r.deleted_at is null
                  and p.deleted_at is null and c.deleted_at is null
                  and p.family_id=? and c.family_id=? and p.branch_id is not null
                order by field(r.kind,'BIOLOGICAL','ADOPTED','STEP'),
                         field(r.parent_role,'FATHER','MOTHER'), r.id
                limit 1
                """, rs -> rs.next() ? UUID.fromString(rs.getString(1)) : null,
                childId.toString(), family.toString(), family.toString());
    }

    public boolean areCloseRelatives(UUID family, UUID firstId, UUID secondId) {
        return isAncestor(family, firstId, secondId) || isAncestor(family, secondId, firstId)
                || shareBiologicalParent(family, firstId, secondId);
    }

    private boolean isAncestor(UUID family, UUID ancestorId, UUID descendantId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                with recursive ancestors(id, depth) as (
                  select r.parent_id, 1
                  from parent_child r
                  join person p on p.id=r.parent_id
                  join person c on c.id=r.child_id
                  where r.child_id=? and r.deleted_at is null
                    and p.deleted_at is null and c.deleted_at is null
                    and p.family_id=? and c.family_id=?
                  union all
                  select r.parent_id, a.depth + 1
                  from ancestors a
                  join parent_child r on r.child_id=a.id and r.deleted_at is null
                  join person p on p.id=r.parent_id
                  join person c on c.id=r.child_id
                  where a.depth < 30 and p.deleted_at is null and c.deleted_at is null
                    and p.family_id=? and c.family_id=?
                )
                select exists(select 1 from ancestors where id=?)
                """, Boolean.class, descendantId.toString(), family.toString(), family.toString(),
                family.toString(), family.toString(), ancestorId.toString()));
    }

    private boolean shareBiologicalParent(UUID family, UUID firstId, UUID secondId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists(
                  select 1 from parent_child a
                  join parent_child b on b.parent_id=a.parent_id
                  join person parent on parent.id=a.parent_id
                  join person first_child on first_child.id=a.child_id
                  join person second_child on second_child.id=b.child_id
                  where a.child_id=? and b.child_id=? and a.kind='BIOLOGICAL' and b.kind='BIOLOGICAL'
                    and a.deleted_at is null and b.deleted_at is null
                    and parent.deleted_at is null and first_child.deleted_at is null
                    and second_child.deleted_at is null
                    and parent.family_id=? and first_child.family_id=? and second_child.family_id=?
                )
                """, Boolean.class, firstId.toString(), secondId.toString(),
                family.toString(), family.toString(), family.toString()));
    }

    public void assignBranchIfMissing(UUID personId, UUID branchId, UUID actorId) {
        if (branchId == null) return;
        jdbc.update("""
                update person
                set branch_id=?, updated_at=utc_timestamp(), updated_by=?
                where id=? and deleted_at is null and branch_id is null
                """, branchId.toString(), actorId.toString(), personId.toString());
    }

    public Set<UUID> descendantsOf(UUID family, UUID personId) {
        return jdbc.query("""
                with recursive descendants(id, depth, path) as (
                  select r.child_id, 1, cast(concat(',', r.parent_id, ',', r.child_id, ',') as char(4000))
                  from parent_child r
                  join person p on p.id=r.parent_id
                  join person c on c.id=r.child_id
                  where r.parent_id=? and r.deleted_at is null
                    and p.deleted_at is null and c.deleted_at is null
                    and p.family_id=? and c.family_id=?
                  union all
                  select r.child_id, d.depth + 1, concat(d.path, r.child_id, ',')
                  from descendants d
                  join parent_child r on r.parent_id=d.id and r.deleted_at is null
                  join person p on p.id=r.parent_id
                  join person c on c.id=r.child_id
                  where d.depth < 30 and p.deleted_at is null and c.deleted_at is null
                    and p.family_id=? and c.family_id=?
                    and locate(concat(',', r.child_id, ','), d.path)=0
                )
                select distinct d.id
                from descendants d join person p on p.id=d.id
                where p.family_id=? and p.deleted_at is null
                """, (rs, rowNum) -> UUID.fromString(rs.getString(1)),
                personId.toString(), family.toString(), family.toString(), family.toString(),
                family.toString(), family.toString()).stream().collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public Graph load(UUID familyId) {
        String family = familyId.toString();
        Graph graph = new Graph();
        jdbc.query("""
                select p.id, p.full_name, c.id, c.full_name, r.parent_role, r.kind
                from parent_child r join person p on p.id=r.parent_id join person c on c.id=r.child_id
                where p.family_id=? and c.family_id=? and r.deleted_at is null
                  and p.deleted_at is null and c.deleted_at is null
                order by field(r.kind,'BIOLOGICAL','ADOPTED','STEP'), r.parent_role, r.id
                """, rs -> {
            UUID parent = UUID.fromString(rs.getString(1));
            UUID child = UUID.fromString(rs.getString(3));
            String kind = switch (rs.getString(6)) {
                case "BIOLOGICAL" -> " ruột";
                case "ADOPTED" -> " nuôi";
                default -> " kế";
            };
            String role = rs.getString(5).equals("FATHER") ? "Cha" : "Mẹ";
            graph.parents.putIfAbsent(child, parent);
            graph.add(child, new Related(parent, rs.getString(2), role + kind, null, null));
            graph.add(parent, new Related(child, rs.getString(4), "Con" + kind, null, null));
        }, family, family);
        jdbc.query("""
                select a.id, a.full_name, b.id, b.full_name, m.id, m.status
                from marriage m join person a on a.id=m.person1_id join person b on b.id=m.person2_id
                where a.family_id=? and b.family_id=? and m.deleted_at is null
                  and a.deleted_at is null and b.deleted_at is null
                order by field(m.status,'MARRIED','WIDOWED','DIVORCED'), m.id
                """, rs -> {
            UUID a = UUID.fromString(rs.getString(1));
            UUID b = UUID.fromString(rs.getString(3));
            UUID marriage = UUID.fromString(rs.getString(5));
            String status = rs.getString(6);
            graph.add(a, new Related(b, rs.getString(4), "Vợ/chồng", marriage, status));
            graph.add(b, new Related(a, rs.getString(2), "Vợ/chồng", marriage, status));
            // FR-31: dâu, rể giữ đời cả khi góa hoặc ly hôn.
            graph.rememberSpouse(a, b);
            graph.rememberSpouse(b, a);
        }, family, family);
        return graph;
    }

    public static class Graph {
        private final Map<UUID, List<Related>> links = new HashMap<>();
        private final Map<UUID, UUID> parents = new LinkedHashMap<>();
        private final Map<UUID, UUID> spouses = new HashMap<>();

        private void rememberSpouse(UUID person, UUID candidate) {
            // Các quan hệ cha mẹ đã được nạp trước. Ưu tiên người có gốc trong họ, rồi tới hôn nhân hiện tại.
            spouses.merge(person, candidate, (old, next) ->
                    !parents.containsKey(old) && parents.containsKey(next) ? next : old);
        }

        private void add(UUID id, Related related) {
            links.computeIfAbsent(id, ignored -> new ArrayList<>()).add(related);
        }

        public List<Related> relatives(UUID id) {
            return links.getOrDefault(id, List.of());
        }

        public int generation(UUID id) {
            Set<UUID> seen = new HashSet<>();
            UUID node = id;
            int depth = 1;
            while (depth < 30 && seen.add(node)) {
                UUID parent = parents.get(node);
                if (parent == null) parent = parents.get(spouses.get(node));
                if (parent == null) break;
                depth++;
                node = parent;
            }
            return depth;
        }

        public Set<UUID> matching(int generation) {
            Set<UUID> ids = new HashSet<>(parents.keySet());
            ids.addAll(spouses.keySet());
            // Đời 1 là phần bù của các nút có thế hệ lớn hơn 1, kể cả người chưa có quan hệ.
            ids.removeIf(id -> generation == 1 ? generation(id) == 1 : generation(id) != generation);
            return ids;
        }
    }
}

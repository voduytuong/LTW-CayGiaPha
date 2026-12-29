package com.giapha.modules.genealogy.repository;

import com.giapha.modules.genealogy.dto.PersonResponse.Related;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
            while (seen.add(node)) {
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

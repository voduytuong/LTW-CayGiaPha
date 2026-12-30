package com.giapha.modules.directory.repository;

import com.giapha.modules.directory.api.ProfileQuery;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Chỉ đọc hồ sơ nghề nghiệp và học vấn, không truy cập bảng của genealogy. */
@Repository
public class ProfileReader implements ProfileQuery {
    private final NamedParameterJdbcTemplate jdbc;

    public ProfileReader(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<UUID, Profile> findProfiles(UUID familyId, Collection<UUID> personIds) {
        if (personIds.isEmpty()) return Map.of();
        Map<UUID, Profile> result = new HashMap<>();
        jdbc.query("""
                select ids.person_id, p.profession, p.job_title, p.workplace, p.field,
                       e.school, e.major, e.degree, e.graduation_year
                from (
                   select person_id from profession_profile
                     where family_id=:family and deleted_at is null and person_id in (:ids)
                   union
                   select person_id from education_profile
                     where family_id=:family and deleted_at is null and person_id in (:ids)
                ) ids
                left join profession_profile p on p.person_id=ids.person_id and p.family_id=:family and p.deleted_at is null
                left join education_profile e on e.person_id=ids.person_id and e.family_id=:family and e.deleted_at is null
                order by p.updated_at desc, e.updated_at desc, p.id, e.id
                """, Map.of("family", familyId.toString(), "ids", personIds.stream().map(UUID::toString).toList()),
                rs -> {
                    result.putIfAbsent(UUID.fromString(rs.getString(1)), new Profile(rs.getString(2),
                            rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6),
                            rs.getString(7), rs.getString(8), rs.getObject(9, Integer.class)));
                });
        return result;
    }
}

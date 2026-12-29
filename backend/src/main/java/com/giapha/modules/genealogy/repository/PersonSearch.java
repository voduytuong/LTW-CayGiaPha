package com.giapha.modules.genealogy.repository;

import com.giapha.common.exception.ApiException;
import com.giapha.common.util.TextNormalizer;
import com.giapha.modules.genealogy.dto.PersonFilter;
import com.giapha.modules.genealogy.entity.Person;
import com.giapha.modules.genealogy.repository.PersonRelations.Graph;
import com.giapha.modules.genealogy.service.PersonAccess.Scope;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

public final class PersonSearch {
    private PersonSearch() {}

    public static PageRequest page(PersonFilter f) {
        if (f.page() < 0 || f.size() < 1 || f.size() > 100 || (long) f.page() * f.size() > Integer.MAX_VALUE) {
            throw ApiException.invalidField("page", "Trang từ 0, kích thước từ 1 đến 100");
        }
        if (f.generation() != null && f.generation() < 1) {
            throw ApiException.invalidField("generation", "Đời phải từ 1");
        }
        if (f.gender() != null && !Set.of("MALE", "FEMALE", "OTHER").contains(f.gender())) {
            throw ApiException.invalidField("gender", "Giới tính không hợp lệ");
        }
        String[] order = f.sort().split(",", -1);
        if (order.length != 2 || !Set.of("fullName", "createdAt").contains(order[0])
                || !Set.of("asc", "desc").contains(order[1])) {
            throw ApiException.invalidField("sort", "Dùng fullName hoặc createdAt, theo asc hoặc desc");
        }
        String key = order[0].equals("fullName") ? "searchName" : "createdAt";
        return PageRequest.of(f.page(), f.size(), Sort.by(Sort.Direction.fromString(order[1]), key)
                .and(Sort.by("id")));
    }

    /** Áp dụng cùng điều kiện cho dữ liệu và COUNT. Không lọc theo cột mà người xem không được biết. */
    public static Specification<Person> where(UUID family, PersonFilter f, Scope scope, Graph graph) {
        return (p, query, cb) -> {
            List<Predicate> rules = new ArrayList<>();
            rules.add(cb.equal(p.get("familyId"), family));
            rules.add(cb.isNull(p.get("deletedAt")));
            String q = TextNormalizer.toSearchName(f.q());
            if (!q.isEmpty()) {
                String escaped = q.replace("!", "!!").replace("%", "!%").replace("_", "!_");
                rules.add(cb.like(p.get("searchName"), "%" + escaped + "%", '!'));
            }
            if (!scope.all() && (f.branchId() != null || f.generation() != null
                    || f.gender() != null || f.isDeceased() != null)) {
                Predicate full = cb.equal(p.get("userId"), scope.userId());
                if (!scope.managed().isEmpty()) full = cb.or(full, p.get("branchId").in(scope.managed()));
                // Cùng mốc tuổi với PersonAccess.isChild, kể cả ngày 29/02 và hồ sơ chỉ có năm.
                var until = cb.coalesce(p.<java.time.LocalDate>get("deathDate"), scope.today());
                Predicate adult = cb.lessThanOrEqualTo(p.get("sixteenthBirthday"), until);
                if (f.gender() != null) adult = cb.and(adult, cb.isTrue(p.get("deceased")));
                if (f.branchId() != null || f.generation() != null) {
                    adult = cb.and(adult, cb.isFalse(p.get("deceased")));
                }
                rules.add(cb.or(full, adult));
            }
            if (f.branchId() != null) rules.add(cb.equal(p.get("branchId"), f.branchId()));
            if (f.gender() != null) rules.add(cb.equal(p.get("gender"), f.gender()));
            if (f.isDeceased() != null) rules.add(cb.equal(p.get("deceased"), f.isDeceased()));
            if (f.generation() != null) {
                var ids = graph.matching(f.generation());
                if (!ids.isEmpty()) {
                    Predicate match = p.get("id").in(ids);
                    rules.add(f.generation() == 1 ? cb.not(match) : match);
                } else if (f.generation() > 1) rules.add(cb.disjunction());
            }
            return cb.and(rules.toArray(Predicate[]::new));
        };
    }
}

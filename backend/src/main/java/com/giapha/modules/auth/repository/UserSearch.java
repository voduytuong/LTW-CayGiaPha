package com.giapha.modules.auth.repository;

import com.giapha.common.util.TextNormalizer;
import com.giapha.modules.auth.dto.AdminUserFilter;
import com.giapha.modules.auth.entity.MemberRole;
import com.giapha.modules.auth.entity.MemberVerification;
import com.giapha.modules.auth.entity.Role;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.entity.UserRole;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** Điều kiện tìm tài khoản ở trang quản trị (FR-84). */
public final class UserSearch {

    private static final char ESCAPE = '!';

    private UserSearch() {
    }

    public static Specification<User> where(AdminUserFilter filter) {
        return (user, query, cb) -> {
            List<Predicate> rules = new ArrayList<>();
            rules.add(cb.isNull(user.get("deletedAt")));
            String name = TextNormalizer.toSearchName(filter.q());
            if (!name.isEmpty()) {
                rules.add(cb.or(cb.like(user.get("searchName"), containing(name), ESCAPE),
                        cb.like(user.get("email"), containing(TextNormalizer.normalizeEmail(filter.q())), ESCAPE)));
            }
            if (filter.status() != null) {
                rules.add(cb.equal(user.get("status"), filter.status()));
            }
            if (filter.role() != null) {
                Predicate isAdmin = isSystemAdmin(user, query, cb);
                rules.add(filter.role() == RoleName.SYSTEM_ADMIN ? isAdmin : cb.not(isAdmin));
            }
            if (filter.familyId() != null || filter.familyHead()) {
                rules.add(belongsToFamily(filter, user, query, cb));
            }
            return cb.and(rules.toArray(Predicate[]::new));
        };
    }

    private static Predicate isSystemAdmin(Root<User> user, CriteriaQuery<?> query, CriteriaBuilder cb) {
        Subquery<Integer> sub = query.subquery(Integer.class);
        Root<UserRole> userRole = sub.from(UserRole.class);
        Root<Role> role = sub.from(Role.class);
        sub.select(cb.literal(1)).where(cb.equal(userRole.get("userId"), user.get("id")),
                cb.equal(userRole.get("roleId"), role.get("id")), cb.isNull(userRole.get("deletedAt")),
                cb.equal(role.get("code"), RoleName.SYSTEM_ADMIN));
        return cb.exists(sub);
    }

    private static Predicate belongsToFamily(AdminUserFilter filter, Root<User> user, CriteriaQuery<?> query,
                                             CriteriaBuilder cb) {
        Subquery<Integer> sub = query.subquery(Integer.class);
        Root<MemberVerification> member = sub.from(MemberVerification.class);
        List<Predicate> rules = new ArrayList<>(List.of(cb.equal(member.get("userId"), user.get("id")),
                cb.equal(member.get("status"), "APPROVED"), cb.isNull(member.get("deletedAt"))));
        if (filter.familyId() != null) {
            rules.add(cb.equal(member.get("familyId"), filter.familyId()));
        }
        if (filter.familyHead()) {
            // Trưởng họ là BRANCH_ADMIN không gán chi (SRS-17).
            rules.add(cb.equal(member.get("role"), MemberRole.BRANCH_ADMIN));
            rules.add(cb.isNull(member.get("branchId")));
        }
        sub.select(cb.literal(1)).where(rules.toArray(Predicate[]::new));
        return cb.exists(sub);
    }

    /** Dấu % và _ người dùng gõ là chữ thường, không phải ký tự đại diện. */
    private static String containing(String text) {
        return "%" + text.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}

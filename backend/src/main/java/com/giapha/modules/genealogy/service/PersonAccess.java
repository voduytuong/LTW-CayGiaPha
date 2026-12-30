package com.giapha.modules.genealogy.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.entity.Person;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class PersonAccess {
    private final MembershipQuery memberships;
    private final BranchQuery branches;

    public PersonAccess(MembershipQuery memberships, BranchQuery branches) {
        this.memberships = memberships;
        this.branches = branches;
    }

    public record Scope(UUID userId, boolean all, Set<UUID> managed, LocalDate today) {
        public boolean full(Person p) {
            return all || userId.equals(p.getUserId())
                    || (p.getBranchId() != null && managed.contains(p.getBranchId()));
        }

        public boolean child(Person p) {
            LocalDate reference = p.getDeathDate() == null ? today : p.getDeathDate();
            return isChild(p.getBirthDate(), p.getBirthYear(), reference);
        }
    }

    /** Gọi sau requireMember. Tính tập chi được quản lý một lần cho cả trang. */
    public Scope scope(UUID family, LocalDate today) {
        var user = CurrentUser.require();
        if (user.isSystemAdmin()) return new Scope(user.userId(), true, Set.of(), today);
        var membership = memberships.getMembership(user.userId());
        if (membership == null || !family.equals(membership.familyId())) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        Set<UUID> managed = membership.isBranchHead() ? branches.getSubtreeIds(membership.branchId()) : Set.of();
        return new Scope(user.userId(), membership.isFamilyHead(), managed, today);
    }

    static boolean isChild(LocalDate birthDate, Integer year, LocalDate reference) {
        if (birthDate != null) return birthDate.plusYears(16).isAfter(reference);
        // Không đủ ngày, tháng để chứng minh đã tròn 16 tuổi thì giữ mức bảo vệ trẻ em.
        return year == null || LocalDate.of(year, 12, 31).plusYears(16).isAfter(reference);
    }
}

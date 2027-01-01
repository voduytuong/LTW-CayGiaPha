package com.giapha.modules.auth.repository;

import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.UserRole;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

    @Query("""
            select r.code from UserRole ur join Role r on r.id = ur.roleId
            where ur.userId = :userId and ur.deletedAt is null
            """)
    Set<RoleName> findRoleNamesByUserId(UUID userId);

    @Query("""
            select count(ur) > 0 from UserRole ur join Role r on r.id = ur.roleId join User u on u.id = ur.userId
            where r.code = :role and ur.deletedAt is null and u.deletedAt is null
            """)
    boolean existsActiveUserWithRole(RoleName role);

    /** Tài khoản này đang hoạt động và còn vai trò đó. */
    @Query("""
            select count(ur) > 0 from UserRole ur join Role r on r.id = ur.roleId join User u on u.id = ur.userId
            where u.id = :userId and r.code = :role and ur.deletedAt is null and u.deletedAt is null
              and u.status = com.giapha.modules.auth.entity.UserStatus.ACTIVE
            """)
    boolean isActiveUserWithRole(UUID userId, RoleName role);

    @Query("select ur from UserRole ur where ur.userId = :userId and ur.roleId = :roleId and ur.deletedAt is null")
    Optional<UserRole> findActive(UUID userId, UUID roleId);

    @Query("""
            select ur.userId as userId, r.code as code from UserRole ur join Role r on r.id = ur.roleId
            where ur.userId in :userIds and ur.deletedAt is null
            """)
    List<RoleView> findRolesOfUsers(Collection<UUID> userIds);

    interface RoleView {

        UUID getUserId();

        RoleName getCode();
    }
}

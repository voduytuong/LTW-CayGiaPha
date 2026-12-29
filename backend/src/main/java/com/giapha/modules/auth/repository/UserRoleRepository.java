package com.giapha.modules.auth.repository;

import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.UserRole;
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
}

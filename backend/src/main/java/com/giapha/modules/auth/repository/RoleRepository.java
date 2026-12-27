package com.giapha.modules.auth.repository;

import com.giapha.modules.auth.entity.Role;
import com.giapha.modules.auth.entity.RoleName;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, UUID> {

    Optional<Role> findByCode(RoleName code);
}

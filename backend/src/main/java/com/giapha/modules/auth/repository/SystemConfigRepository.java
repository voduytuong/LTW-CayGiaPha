package com.giapha.modules.auth.repository;

import com.giapha.modules.auth.entity.SystemConfig;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SystemConfigRepository extends JpaRepository<SystemConfig, UUID> {

    @Query("select c from SystemConfig c where c.deletedAt is null order by c.configKey")
    List<SystemConfig> findAllActive();
}

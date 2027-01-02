package com.giapha.modules.genealogy.repository;

import com.giapha.modules.genealogy.entity.Marriage;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarriageRepository extends JpaRepository<Marriage, UUID> {
    Optional<Marriage> findByIdAndDeletedAtIsNull(UUID id);
}
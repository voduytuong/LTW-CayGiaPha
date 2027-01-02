package com.giapha.modules.genealogy.repository;

import com.giapha.modules.genealogy.entity.ParentChild;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParentChildRepository extends JpaRepository<ParentChild, UUID> {
    Optional<ParentChild> findByParentIdAndChildIdAndDeletedAtIsNull(UUID parentId, UUID childId);
}
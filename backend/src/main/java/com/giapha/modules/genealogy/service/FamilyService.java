package com.giapha.modules.genealogy.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.genealogy.api.FamilyQuery;
import com.giapha.modules.genealogy.entity.Family;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dòng họ (FR-16, FR-17). Module khác đọc qua {@link FamilyQuery}. */
@Service
public class FamilyService implements FamilyQuery {

    private final FamilyRepository familyRepository;

    public FamilyService(FamilyRepository familyRepository) {
        this.familyRepository = familyRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public FamilyView getFamily(UUID familyId) {
        Family family = familyRepository.findByIdAndDeletedAtIsNull(familyId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        return new FamilyView(family.getId(), family.getName(), family.getDescription());
    }
}

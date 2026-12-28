package com.giapha.modules.auth.service;

import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.auth.repository.MemberVerificationRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tư cách thành viên dòng họ. Module khác đọc qua {@link MembershipQuery}. */
@Service
public class MembershipService implements MembershipQuery {

    private final MemberVerificationRepository repository;

    public MembershipService(MemberVerificationRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public MembershipView getMembership(UUID userId) {
        return repository.findApprovedByUserId(userId)
                .map(m -> new MembershipView(m.getFamilyId(), m.getBranchId(), m.getRole().name()))
                .orElse(null);
    }
}

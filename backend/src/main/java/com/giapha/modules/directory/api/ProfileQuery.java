package com.giapha.modules.directory.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Dữ liệu bổ sung cho một trang hồ sơ. Bên gọi chỉ gửi mã được phép xem. */
public interface ProfileQuery {
    Map<UUID, Profile> findProfiles(UUID familyId, Collection<UUID> personIds);

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Profile(String profession, String jobTitle, String workplace, String field, String school,
                   String major, String degree, Integer graduationYear) {}
}

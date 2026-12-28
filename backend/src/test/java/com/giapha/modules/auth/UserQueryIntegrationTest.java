package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.entity.UserStatus;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.support.IntegrationTest;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class UserQueryIntegrationTest {

    @Autowired
    private UserQuery userQuery;
    @Autowired
    private UserRepository users;

    @Test
    void returnsNamesOfKnownAccountsOnly() {
        User an = save("Nguyễn Văn An");
        User binh = save("Trần Thị Bình");
        UUID unknown = UUID.randomUUID();

        assertThat(userQuery.getFullNames(List.of(an.getId(), binh.getId(), unknown, an.getId())))
                .isEqualTo(Map.of(an.getId(), "Nguyễn Văn An", binh.getId(), "Trần Thị Bình"));
        assertThat(userQuery.getFullNames(List.of())).isEmpty();
    }

    @Test
    void returnsCurrentStatus() {
        User locked = save("Lê Văn Cường");
        assertThat(userQuery.getStatus(locked.getId())).isEqualTo(UserStatus.ACTIVE);

        locked.lock("Vi phạm quy định");
        users.flush();

        assertThat(userQuery.getStatus(locked.getId())).isEqualTo(UserStatus.LOCKED);
    }

    @Test
    void unknownAccountHasNoStatus() {
        assertThatThrownBy(() -> userQuery.getStatus(UUID.randomUUID())).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.NOT_FOUND_001));
    }

    private User save(String fullName) {
        return users.saveAndFlush(new User("query-" + UUID.randomUUID() + "@example.com", "$2a$10$khong-phai-bam-that",
                fullName, null, LocalDate.of(1990, 1, 1)));
    }
}

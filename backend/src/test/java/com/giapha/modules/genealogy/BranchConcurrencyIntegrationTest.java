package com.giapha.modules.genealogy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Hai yêu cầu đổi chi cha đến cùng lúc không được tạo vòng lặp (FR-18). Mỗi yêu cầu cần giao dịch riêng nên lớp này
 * không bọc giao dịch của kiểm thử, dữ liệu thử tự xóa sau mỗi ca.
 */
@IntegrationTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class BranchConcurrencyIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    private final UUID familyId = UUID.randomUUID();
    private final UUID branchHead = UUID.randomUUID();
    private final UUID root = UUID.randomUUID();
    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();

    @BeforeEach
    void insertFamilyWithTwoSiblingBranches() {
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, 'Họ thử', UTC_TIMESTAMP(), UTC_TIMESTAMP())", familyId.toString());
        insertBranch(root, null);
        insertBranch(first, root);
        insertBranch(second, root);
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                branchHead.toString(), branchHead + "@branch-test.example.com");
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, branch_id, role, status, created_at,"
                        + " updated_at) VALUES (?, ?, ?, ?, 'BRANCH_ADMIN', 'APPROVED', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), branchHead.toString(), familyId.toString(), root.toString());
    }

    @AfterEach
    void deleteTestData() {
        jdbc.update("DELETE FROM audit_log WHERE family_id = ?", familyId.toString());
        jdbc.update("DELETE FROM member_verification WHERE family_id = ?", familyId.toString());
        jdbc.update("DELETE FROM users WHERE id = ?", branchHead.toString());
        jdbc.update("UPDATE branch SET parent_branch_id = NULL WHERE family_id = ?", familyId.toString());
        jdbc.update("DELETE FROM branch WHERE family_id = ?", familyId.toString());
        jdbc.update("DELETE FROM family WHERE id = ?", familyId.toString());
    }

    @RepeatedTest(3)
    void movingTwoBranchesUnderEachOtherSucceedsOnlyOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Integer> moveFirst = pool.submit(() -> move(first, second, start));
            Future<Integer> moveSecond = pool.submit(() -> move(second, first, start));
            start.countDown();

            // Yêu cầu đến sau thấy chi cha mới đang là chi con của mình.
            assertThat(List.of(moveFirst.get(), moveSecond.get())).containsExactlyInAnyOrder(200, 409);
        } finally {
            pool.shutdownNow();
        }
    }

    private int move(UUID branchId, UUID parentId, CountDownLatch start) throws Exception {
        start.await();
        return mvc.perform(patch("/api/v1/branches/" + branchId).with(TestLogin.as(branchHead, "MEMBER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"parentBranchId\":\"" + parentId + "\"}")).andReturn().getResponse().getStatus();
    }

    private void insertBranch(UUID id, UUID parentId) {
        jdbc.update("INSERT INTO branch (id, family_id, name, parent_branch_id, created_at, updated_at)"
                        + " VALUES (?, ?, 'Chi thử', ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), familyId.toString(), parentId == null ? null : parentId.toString());
    }
}

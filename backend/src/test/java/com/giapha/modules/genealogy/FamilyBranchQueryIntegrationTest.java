package com.giapha.modules.genealogy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.api.BranchQuery.BranchView;
import com.giapha.modules.genealogy.api.FamilyQuery;
import com.giapha.modules.genealogy.api.FamilyQuery.FamilyView;
import com.giapha.support.IntegrationTest;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class FamilyBranchQueryIntegrationTest {

    @Autowired
    private FamilyQuery familyQuery;
    @Autowired
    private BranchQuery branchQuery;
    @Autowired
    private JdbcTemplate jdbc;

    private UUID familyId;
    private UUID root;
    private UUID child;
    private UUID grandChild;

    @BeforeEach
    void createFamilyWithThreeBranchLevels() {
        familyId = insertFamily("Họ Lâm");
        root = insertBranch(familyId, null);
        child = insertBranch(familyId, root);
        grandChild = insertBranch(familyId, child);
    }

    @Test
    void returnsFamilyAndBranch() {
        assertThat(familyQuery.getFamily(familyId)).isEqualTo(new FamilyView(familyId, "Họ Lâm", "Mô tả"));
        assertThat(branchQuery.getBranch(child))
                .isEqualTo(new BranchView(child, familyId, "Chi họ", root, null, null));
    }

    @Test
    void unknownOrDeletedFamilyIsNotFound() {
        delete("family", familyId);

        assertNotFound(() -> familyQuery.getFamily(familyId));
        assertNotFound(() -> familyQuery.getFamily(UUID.randomUUID()));
    }

    @Test
    void unknownOrDeletedBranchIsNotFound() {
        delete("branch", grandChild);

        assertNotFound(() -> branchQuery.getBranch(grandChild));
        assertNotFound(() -> branchQuery.getSubtreeIds(grandChild));
        assertNotFound(() -> branchQuery.getBranch(UUID.randomUUID()));
    }

    @Test
    void subtreeSkipsDeletedAndUnrelatedBranches() {
        UUID deleted = insertBranch(familyId, root);
        delete("branch", deleted);
        insertBranch(familyId, null);
        insertBranch(insertFamily("Họ Nguyễn"), null);

        assertThat(branchQuery.getSubtreeIds(root)).containsExactlyInAnyOrder(root, child, grandChild);
        assertThat(branchQuery.getSubtreeIds(grandChild)).containsExactly(grandChild);
    }

    @Test
    void subtreeStopsWhenBranchesFormCycle() {
        jdbc.update("UPDATE branch SET parent_branch_id = ? WHERE id = ?", grandChild.toString(), root.toString());

        assertThat(branchQuery.getSubtreeIds(root)).containsExactlyInAnyOrder(root, child, grandChild);
    }

    private UUID insertFamily(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, description, created_at, updated_at)"
                + " VALUES (?, ?, 'Mô tả', UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString(), name);
        return id;
    }

    private UUID insertBranch(UUID family, UUID parent) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO branch (id, family_id, name, parent_branch_id, created_at, updated_at)"
                        + " VALUES (?, ?, 'Chi họ', ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), family.toString(), parent == null ? null : parent.toString());
        return id;
    }

    private void delete(String table, UUID id) {
        jdbc.update("UPDATE " + table + " SET deleted_at = UTC_TIMESTAMP() WHERE id = ?", id.toString());
    }

    private static void assertNotFound(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.NOT_FOUND_001));
    }
}


package com.giapha.modules.genealogy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.genealogy.dto.TreeResponse.Edge;
import com.giapha.modules.genealogy.dto.TreeResponse.Node;
import com.giapha.modules.genealogy.service.TreeService;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;

@IntegrationTest
class FamilyTreeApiIntegrationTest {

    @Autowired private TreeService service;
    @Autowired private JdbcTemplate db;

    @Test
    void treeChecksPermissionDepthAndPrivacy() {
        UUID family = family();
        UUID other = family();

        UUID child = person(family);
        UUID outside = person(other);

        signIn(family);

        try {
            var tree = service.loadTree(family, null, 3);

            assertThat(tree.nodes()).hasSize(1);
            assertThat(tree.edges()).isEmpty();

            var node = tree.nodes().get(0);

            assertThat(node.id()).isEqualTo(child);
            assertThat(node.gender()).isNull();
            assertThat(node.isDeceased()).isNull();
            assertThat(node.hasMoreChildren()).isFalse();

            var subtree = service.loadTree(family, child, 1);
            assertThat(subtree.nodes()).hasSize(1);

            assertThatThrownBy(
                () -> service.loadTree(family, null, 11)
            ).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode())
                    .isEqualTo(ErrorCode.VALID_001));

            assertThatThrownBy(
                () -> service.loadTree(family, null, 0)
            ).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode())
                    .isEqualTo(ErrorCode.VALID_001));

            assertThatThrownBy(
                () -> service.loadTree(other, null, 3)
            ).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode())
                    .isEqualTo(ErrorCode.PERM_001));

            assertThatThrownBy(
                () -> service.loadTree(family, outside, 3)
            ).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode())
                    .isEqualTo(ErrorCode.PERM_001));

        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void treeReturnsEveryRelationshipOnce() {
        UUID family = family();
        UUID root = adult(family, "Gốc");
        UUID divorced = adult(family, "Vợ cũ");
        UUID widowed = adult(family, "Vợ đã mất");
        UUID wife = adult(family, "Vợ");
        UUID son = adult(family, "Con ruột");
        UUID adopted = adult(family, "Con nuôi");
        UUID step = adult(family, "Con kế");

        marry(root, divorced, "DIVORCED");
        marry(widowed, root, "WIDOWED");
        marry(root, wife, "MARRIED");
        parent(root, son, "BIOLOGICAL");
        parent(root, adopted, "ADOPTED");
        parent(root, step, "STEP");
        signIn(family);

        try {
            var tree = service.loadTree(family, null, 3);

            assertThat(tree.nodes()).extracting(Node::id).containsExactlyInAnyOrder(
                root, divorced, widowed, wife, son, adopted, step);
            assertThat(tree.edges()).extracting(FamilyTreeApiIntegrationTest::describe).containsExactlyInAnyOrder(
                pair(root, divorced) + "DIVORCED",
                pair(root, widowed) + "WIDOWED",
                pair(root, wife) + "MARRIED",
                root + ">" + son + " BIOLOGICAL",
                root + ">" + adopted + " ADOPTED",
                root + ">" + step + " STEP");

            var firstGeneration = service.loadTree(family, null, 1);

            assertThat(firstGeneration.nodes()).extracting(Node::id)
                .containsExactlyInAnyOrder(root, divorced, widowed, wife);
            assertThat(firstGeneration.nodes()).filteredOn(Node::hasMoreChildren)
                .extracting(Node::id).containsExactly(root);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /** Mẹ có cha ghi trong họ nên ở đời 2, cha ở đời 3, con ở đời 4. */
    @Test
    void depthCountsGenerationsWhenWifeHasParentsInFamily() {
        UUID family = family();
        UUID ancestor = adult(family, "Cụ");
        UUID grandfather = adult(family, "Ông nội");
        UUID father = adult(family, "Cha");
        UUID maternal = adult(family, "Ông ngoại");
        UUID mother = adult(family, "Mẹ");
        UUID child = adult(family, "Con");

        parent(ancestor, grandfather, "BIOLOGICAL");
        parent(grandfather, father, "BIOLOGICAL");
        parent(maternal, mother, "BIOLOGICAL");
        marry(father, mother, "MARRIED");
        parent(father, child, "BIOLOGICAL");
        signIn(family);

        try {
            var tree = service.loadTree(family, null, 3);

            assertThat(tree.nodes()).extracting(Node::id)
                .containsExactlyInAnyOrder(ancestor, grandfather, father, maternal, mother);
            assertThat(tree.nodes()).filteredOn(Node::hasMoreChildren)
                .extracting(Node::id).containsExactly(father);

            assertThat(service.loadTree(family, father, 2).nodes()).extracting(Node::id)
                .containsExactlyInAnyOrder(father, mother, child);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static String describe(Edge edge) {
        boolean marriage = List.of("MARRIED", "DIVORCED", "WIDOWED").contains(edge.type());

        return marriage
            ? pair(edge.source(), edge.target()) + edge.type()
            : edge.source() + ">" + edge.target() + " " + edge.type();
    }

    /** Cạnh hôn nhân không có chiều nên xếp hai mã theo thứ tự cố định. */
    private static String pair(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? a + "=" + b + " " : b + "=" + a + " ";
    }

    private void signIn(UUID family) {
        UUID user = UUID.randomUUID();

        db.update(
            "insert into users(id,email,password_hash,full_name,"
            + "search_name,date_of_birth,created_at,updated_at)"
            + " values(?,?,'x','An','an','1990-01-01',now(),now())",
            user.toString(), user + "@example.com"
        );

        db.update(
            "insert into member_verification(id,user_id,family_id,"
            + "role,status,created_at,updated_at)"
            + " values(uuid(),?,?,'MEMBER','APPROVED',now(),now())",
            user.toString(), family.toString()
        );

        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
            TestLogin.authentication(user, "MEMBER")
        );
        SecurityContextHolder.setContext(context);
    }

    private UUID family() {
        UUID id = UUID.randomUUID();

        db.update(
            "insert into family(id,name,created_at,updated_at)"
            + " values(?,'Test family',now(),now())",
            id.toString()
        );

        return id;
    }

    private UUID person(UUID family) {
        UUID id = UUID.randomUUID();

        db.update(
            "insert into person(id,family_id,full_name,search_name,"
            + "gender,birth_date,created_at,updated_at)"
            + " values(?,?,'An','an','OTHER',"
            + "current_date - interval 5 year,now(),now())",
            id.toString(), family.toString()
        );

        return id;
    }

    private UUID adult(UUID family, String name) {
        UUID id = UUID.randomUUID();

        db.update(
            "insert into person(id,family_id,full_name,search_name,"
            + "gender,birth_date,created_at,updated_at)"
            + " values(?,?,?,?,'OTHER','1950-01-01',now(),now())",
            id.toString(), family.toString(), name, name.toLowerCase()
        );

        return id;
    }

    private void parent(UUID parent, UUID child, String kind) {
        db.update(
            "insert into parent_child(id,parent_id,child_id,parent_role,"
            + "kind,created_at,updated_at)"
            + " values(uuid(),?,?,'FATHER',?,now(),now())",
            parent.toString(), child.toString(), kind
        );
    }

    private void marry(UUID a, UUID b, String status) {
        db.update(
            "insert into marriage(id,person1_id,person2_id,status,"
            + "created_at,updated_at) values(uuid(),?,?,?,now(),now())",
            a.toString(), b.toString(), status
        );
    }
}

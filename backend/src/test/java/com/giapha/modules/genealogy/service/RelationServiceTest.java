package com.giapha.modules.genealogy.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.genealogy.dto.LinkParentRequest;
import com.giapha.modules.genealogy.entity.Family;
import com.giapha.modules.genealogy.entity.ParentChild;
import com.giapha.modules.genealogy.entity.ParentChildKind;
import com.giapha.modules.genealogy.entity.ParentRole;
import com.giapha.modules.genealogy.entity.Person;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import com.giapha.modules.genealogy.repository.MarriageRepository;
import com.giapha.modules.genealogy.repository.ParentChildRepository;
import com.giapha.modules.genealogy.repository.PersonRelations;
import com.giapha.modules.genealogy.repository.PersonRepository;
import jakarta.validation.Validator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

class RelationServiceTest {

    private final UUID familyId = UUID.randomUUID();
    private final UUID parentId = UUID.randomUUID();
    private final UUID childId = UUID.randomUUID();

    @Mock private Validator validator;
    @Mock private PersonRepository people;
    @Mock private FamilyRepository families;
    @Mock private ParentChildRepository parentChildren;
    @Mock private MarriageRepository marriages;
    @Mock private PersonRelations relations;
    @Mock private PermissionGuard guard;
    @Mock private AuditLogger audit;

    private RelationService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new RelationService(validator, people, families, parentChildren, marriages, relations, guard, audit);
        when(validator.validate(any(LinkParentRequest.class))).thenReturn(Set.of());
        when(people.findFamilyId(childId)).thenReturn(Optional.of(familyId));
        when(families.lockById(familyId)).thenReturn(Optional.of(new Family("Họ", null)));
        Person child = person(childId);
        Person parent = person(parentId);
        when(people.findByIdAndDeletedAtIsNull(childId)).thenReturn(Optional.of(child));
        when(people.findByIdAndDeletedAtIsNull(parentId)).thenReturn(Optional.of(parent));
    }

    @Test
    void rejectsDuplicateParentChildPairBeforeCheckingBiologicalRole() {
        when(relations.hasPair(familyId, parentId, childId)).thenReturn(true);

        assertThatThrownBy(() -> service.recordParent(childId,
                new LinkParentRequest(parentId, ParentRole.FATHER, ParentChildKind.BIOLOGICAL)))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).getCode())
                .isEqualTo(ErrorCode.CONFLICT_001);

        verify(relations, never()).hasBiologicalRole(any(), any(), any());
        verify(parentChildren, never()).saveAndFlush(any(ParentChild.class));
    }

    @Test
    void rejectsSecondBiologicalParentWithSameRole() {
        when(relations.hasPair(familyId, parentId, childId)).thenReturn(false);
        when(relations.hasBiologicalRole(familyId, childId, "MOTHER")).thenReturn(true);

        assertThatThrownBy(() -> service.recordParent(childId,
                new LinkParentRequest(parentId, ParentRole.MOTHER, ParentChildKind.BIOLOGICAL)))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).getCode())
                .isEqualTo(ErrorCode.GEN_001);

        verify(relations, never()).createsCycle(any(), any(), any());
        verify(parentChildren, never()).saveAndFlush(any(ParentChild.class));
    }

    @Test
    void rejectsAnAncestorCycleWithoutWritingRelation() {
        when(relations.hasPair(familyId, parentId, childId)).thenReturn(false);
        when(relations.hasBiologicalRole(familyId, childId, "FATHER")).thenReturn(false);
        when(relations.createsCycle(familyId, parentId, childId)).thenReturn(true);

        assertThatThrownBy(() -> service.recordParent(childId,
                new LinkParentRequest(parentId, ParentRole.FATHER, ParentChildKind.BIOLOGICAL)))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).getCode())
                .isEqualTo(ErrorCode.GEN_002);

        verify(parentChildren, never()).saveAndFlush(any(ParentChild.class));
    }

    @Test
    void rejectsParentFromAnotherFamilyWithoutWritingRelation() {
        UUID otherFamilyId = UUID.randomUUID();
        Person parent = person(parentId);
        when(parent.getFamilyId()).thenReturn(otherFamilyId);
        when(people.findByIdAndDeletedAtIsNull(parentId)).thenReturn(Optional.of(parent));

        assertThatThrownBy(() -> service.recordParent(childId,
                new LinkParentRequest(parentId, ParentRole.FATHER, ParentChildKind.BIOLOGICAL)))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).getCode())
                .isEqualTo(ErrorCode.PERM_001);

        verify(parentChildren, never()).saveAndFlush(any(ParentChild.class));
    }

    private Person person(UUID id) {
        Person person = org.mockito.Mockito.mock(Person.class);
        when(person.getId()).thenReturn(id);
        when(person.getFamilyId()).thenReturn(familyId);
        return person;
    }
}

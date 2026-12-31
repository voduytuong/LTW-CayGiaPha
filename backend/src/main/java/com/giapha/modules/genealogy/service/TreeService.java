
package com.giapha.modules.genealogy.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.genealogy.api.PersonQuery;
import com.giapha.modules.genealogy.api.PersonQuery.PersonView;
import com.giapha.modules.genealogy.dto.TreeResponse;
import com.giapha.modules.genealogy.dto.TreeResponse.Node;
import com.giapha.modules.genealogy.dto.TreeResponse.Edge;
import com.giapha.modules.genealogy.repository.PersonRelations;

import java.util.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TreeService {

    private final PersonQuery personQuery;
    private final PersonRelations relations;

    public TreeService(PersonQuery personQuery,
                       PersonRelations relations) {
        this.personQuery = personQuery;
        this.relations = relations;
    }

    public TreeResponse loadTree(UUID familyId,
                                 UUID rootId,
                                 int depth) {

        if (depth < 1 || depth > 10) {
            throw new ApiException(ErrorCode.VALID_001);
        }

        // Thành viên đã qua kiểm tra quyền và che thông tin riêng tư
        List<PersonView> people =
                personQuery.listByFamily(familyId);

        Map<UUID, PersonView> peopleMap =
                new LinkedHashMap<>();

        for (PersonView person : people) {
            peopleMap.put(person.id(), person);
        }

        // Người gốc phải thuộc dòng họ này
        if (rootId != null && !peopleMap.containsKey(rootId)) {
            personQuery.getPerson(rootId);
            throw new ApiException(ErrorCode.PERM_001);
        }

        if (people.isEmpty()) {
            return new TreeResponse(List.of(), List.of());
        }

        // Chỉ nạp quan hệ một lần
        PersonRelations.Graph graph = relations.load(familyId);

        Map<UUID, Integer> levels = new LinkedHashMap<>();
        Deque<UUID> queue = new ArrayDeque<>();

        if (rootId != null) {
            levels.put(rootId, 1);
            queue.add(rootId);
        } else {
            for (PersonView person : people) {
                if (graph.generation(person.id()) == 1) {
                    levels.put(person.id(), 1);
                    queue.add(person.id());
                }
            }
        }

        // Duyệt con và vợ chồng theo từng đời
        while (!queue.isEmpty()) {
            UUID current = queue.removeFirst();
            int level = levels.get(current);

            for (var relative : graph.relatives(current)) {
                UUID target = relative.personId();

                if (!peopleMap.containsKey(target)) {
                    continue;
                }

                boolean spouse = relative.marriageStatus() != null;
                boolean child = relative.relationship()
                        .startsWith("Con");

                if (!spouse && !child) {
                    continue;
                }

                int nextLevel = spouse ? level : level + 1;

                if (nextLevel > depth) {
                    continue;
                }

                // Dâu, rể có cha mẹ ghi trong họ thì chồng hoặc vợ có thể ở đời sau: tải từ đầu phải tính theo số đời
                if (rootId == null && graph.generation(target) > depth) {
                    continue;
                }

                Integer previous = levels.get(target);

                if (previous == null || nextLevel < previous) {
                    levels.put(target, nextLevel);
                    queue.addLast(target);
                }
            }
        }

        List<Node> nodes = new ArrayList<>();
        Set<Edge> edges = new LinkedHashSet<>();

        for (UUID id : levels.keySet()) {
            PersonView person = peopleMap.get(id);

            boolean hasMoreChildren = graph.relatives(id)
                    .stream()
                    .anyMatch(relative ->
                            relative.relationship().startsWith("Con")
                            && peopleMap.containsKey(relative.personId())
                            && !levels.containsKey(relative.personId()));

            nodes.add(new Node(
                    person.id(),
                    person.fullName(),
                    person.gender(),
                    person.birthYear(),
                    graph.generation(id),
                    person.isDeceased(),
                    person.deathYear(),
                    hasMoreChildren
            ));

            for (var relative : graph.relatives(id)) {
                UUID target = relative.personId();

                if (!levels.containsKey(target)) {
                    continue;
                }

                // Hôn nhân
                if (relative.marriageStatus() != null) {
                    if (id.compareTo(target) < 0) {
                        edges.add(new Edge(
                                id,
                                target,
                                relative.marriageStatus()
                        ));
                    }

                    continue;
                }

                // Cha mẹ với con
                String relationship = relative.relationship();

                String type = switch (relationship) {
                    case "Con ruột" -> "BIOLOGICAL";
                    case "Con nuôi" -> "ADOPTED";
                    case "Con kế" -> "STEP";
                    default -> null;
                };

                if (type != null) {
                    edges.add(new Edge(id, target, type));
                }
            }
        }

        return new TreeResponse(nodes, new ArrayList<>(edges));
    }
}

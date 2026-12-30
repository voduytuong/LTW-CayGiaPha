package com.giapha.modules.genealogy.dto;

import java.util.List;
import java.util.UUID;

public record TreeResponse(
        List<Node> nodes,
        List<Edge> edges
) {
    public record Node(
            UUID id,
            String fullName,
            String gender,
            Integer birthYear,
            int generation,
            Boolean isDeceased,
            Integer deathYear,
            boolean hasMoreChildren
    ) {}

    public record Edge(
            UUID source,
            UUID target,
            String type
    ) {}
}
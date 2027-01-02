package com.giapha.modules.genealogy.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.genealogy.dto.LinkParentRequest;
import com.giapha.modules.genealogy.dto.ParentChildResponse;
import com.giapha.modules.genealogy.service.RelationService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/persons/{id}/parents")
public class ParentChildController {

    private final RelationService relations;

    public ParentChildController(RelationService relations) {
        this.relations = relations;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ParentChildResponse> linkParent(@PathVariable UUID id,
            @Valid @RequestBody LinkParentRequest request) {
        return ApiResponse.ok(relations.recordParent(id, request));
    }

    @DeleteMapping("/{parentId}")
    public ApiResponse<Void> unlinkParent(@PathVariable UUID id, @PathVariable UUID parentId) {
        relations.unlinkParent(id, parentId);
        return ApiResponse.ok(null);
    }
}
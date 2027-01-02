package com.giapha.modules.genealogy.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.genealogy.dto.DivorceRequest;
import com.giapha.modules.genealogy.dto.MarriageRequest;
import com.giapha.modules.genealogy.dto.MarriageResponse;
import com.giapha.modules.genealogy.service.RelationService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MarriageController {

    private final RelationService relations;

    public MarriageController(RelationService relations) {
        this.relations = relations;
    }

    @PostMapping("/marriages")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MarriageResponse> recordMarriage(@Valid @RequestBody MarriageRequest request) {
        return ApiResponse.ok(relations.recordMarriage(request));
    }

    @PatchMapping("/marriages/{id}")
    public ApiResponse<MarriageResponse> recordDivorce(@PathVariable UUID id,
            @Valid @RequestBody DivorceRequest request) {
        return ApiResponse.ok(relations.divorce(id, request));
    }

    @DeleteMapping("/marriages/{id}")
    public ApiResponse<Void> unlinkMarriage(@PathVariable UUID id) {
        relations.unlinkMarriage(id);
        return ApiResponse.ok(null);
    }
}
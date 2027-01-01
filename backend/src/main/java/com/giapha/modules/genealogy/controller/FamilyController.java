package com.giapha.modules.genealogy.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.common.web.PageResponse;
import com.giapha.modules.genealogy.dto.FamilyRequest;
import com.giapha.modules.genealogy.dto.FamilyResponse;
import com.giapha.modules.genealogy.dto.FamilyUpdateRequest;
import com.giapha.modules.genealogy.service.FamilyService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Dòng họ (FR-16, FR-17). Tên hàm trùng operationId trong docs/openapi/genealogy.yaml. */
@RestController
@RequestMapping("/api/v1/families")
public class FamilyController {

    private final FamilyService familyService;

    public FamilyController(FamilyService familyService) {
        this.familyService = familyService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FamilyResponse> createFamily(@Valid @RequestBody FamilyRequest request) {
        return ApiResponse.ok(familyService.create(request));
    }

    @GetMapping
    public PageResponse<FamilyResponse> listFamilies(@RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size,
                                                     @RequestParam(defaultValue = "createdAt,desc") String sort) {
        return PageResponse.of(familyService.list(page, size, sort));
    }

    @GetMapping("/{id}")
    public ApiResponse<FamilyResponse> getFamily(@PathVariable UUID id) {
        return ApiResponse.ok(familyService.get(id));
    }

    @PatchMapping("/{id}")
    public ApiResponse<FamilyResponse> updateFamily(@PathVariable UUID id,
                                                    @Valid @RequestBody FamilyUpdateRequest request) {
        return ApiResponse.ok(familyService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteFamily(@PathVariable UUID id) {
        familyService.delete(id);
        return ApiResponse.ok(null);
    }
}

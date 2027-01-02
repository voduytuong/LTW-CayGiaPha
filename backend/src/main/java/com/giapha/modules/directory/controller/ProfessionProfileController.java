package com.giapha.modules.directory.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.directory.dto.ProfessionProfileRequest;
import com.giapha.modules.directory.dto.ProfessionProfileResponse;
import com.giapha.modules.directory.service.ProfessionProfileService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/directory/members/{id}/profession-profile")
public class ProfessionProfileController {
    private final ProfessionProfileService service;

    public ProfessionProfileController(ProfessionProfileService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<ProfessionProfileResponse> read(@PathVariable UUID id) {
        return ApiResponse.ok(service.read(id));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<ProfessionProfileResponse>> update(@PathVariable UUID id,
            @Valid @RequestBody ProfessionProfileRequest request) {
        var result = service.update(id, request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ApiResponse.ok(result.profile()));
    }
}
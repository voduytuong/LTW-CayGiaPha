package com.giapha.modules.genealogy.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.common.web.PageResponse;
import com.giapha.modules.genealogy.dto.PersonFilter;
import com.giapha.modules.genealogy.dto.PersonRequest;
import com.giapha.modules.genealogy.dto.PersonUpdateRequest;
import com.giapha.modules.genealogy.dto.PersonResponse;
import com.giapha.modules.genealogy.service.PersonService;
import com.giapha.modules.genealogy.service.DeathService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class PersonController {
    private final PersonService service;
    private final DeathService deaths;

    public PersonController(PersonService service, DeathService deaths) {
        this.service = service;
        this.deaths = deaths;
    }

    @GetMapping("/families/{id}/persons")
    public PageResponse<PersonResponse> listPersons(@PathVariable UUID id,
            @RequestParam(required = false) String q, @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) Integer generation, @RequestParam(required = false) String gender,
            @RequestParam(required = false) Boolean isDeceased, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(defaultValue = "fullName,asc") String sort) {
        return PageResponse.of(service.list(id, new PersonFilter(q, branchId, generation, gender,
                isDeceased, page, size, sort)));
    }

    @PostMapping("/families/{id}/persons")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PersonResponse> createPerson(@PathVariable UUID id, @Valid @RequestBody PersonRequest request) {
        return ApiResponse.ok(service.create(id, request));
    }

    @GetMapping("/persons/{id}")
    public ApiResponse<PersonResponse> readPerson(@PathVariable UUID id) {
        return ApiResponse.ok(service.read(id));
    }

    @PutMapping("/persons/{id}")
    public ApiResponse<PersonResponse> updatePerson(@PathVariable UUID id, @Valid @RequestBody PersonUpdateRequest request) {
        if (request.isClearDeathRequest()) {
            deaths.clearMistakenDeath(id);
            return ApiResponse.ok(service.read(id));
        }
        return ApiResponse.ok(service.update(id, request));
    }

    @DeleteMapping("/persons/{id}")
    public ApiResponse<Void> deletePerson(@PathVariable UUID id) {
        service.delete(id);
        return ApiResponse.ok(null);
    }
}
